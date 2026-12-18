import type { ApiClient } from '../client';
import {
  ApiError,
  type AppNotification,
  type Building,
  type InventoryItem,
  type LoginResult,
  type Metrics,
  type Paged,
  type Priority,
  type Report,
  type ReportInput,
  type ReportQuery,
  type ReportStatus,
  type SystemStatus,
  type User,
  type WeeklySummary,
} from '../types';
import { validateReportInput } from '../../lib/validation';
import { createSeed, type SeedData, type SeedReport, type SeedUser } from './seed';
import { triage } from './triage';

const PRIORITY_RANK: Record<Priority, number> = { HIGH: 3, MEDIUM: 2, LOW: 1 };
const NEXT_STATUS: Record<ReportStatus, ReportStatus | null> = {
  PENDING: 'IN_PROGRESS',
  IN_PROGRESS: 'RESOLVED',
  RESOLVED: null,
};
const DAY = 24 * 60 * 60_000;

interface StoredNotification extends AppNotification {
  userId: string;
}

export interface MockOptions {
  /** Artificial delay for every call, so loading states are visible. Use 0 in tests. */
  latencyMs?: number;
  now?: () => number;
}

/**
 * In-memory backend used in MOCK mode. It applies the same rules as the real API will:
 * authentication, role checks, ownership (404 for other people's reports), validation,
 * duplicate detection, mock AI triage with fallback, routing by building and the status workflow.
 */
export class MockApiClient implements ApiClient {
  readonly mode = 'mock' as const;

  private db: SeedData;
  private token: string | null = null;
  private sessions = new Map<string, string>(); // token -> user id
  private notifications: StoredNotification[] = [];
  private summaries: WeeklySummary[] = [];
  private aiAvailable = true;
  private nextNotification = 1;
  private nextSummary = 1;
  private latencyMs: number;
  private now: () => number;

  constructor(options: MockOptions = {}) {
    this.latencyMs = options.latencyMs ?? 0;
    this.now = options.now ?? Date.now;
    this.db = createSeed(this.now());
    this.seedExtras();
  }

  // ---------------------------------------------------------------- demo helpers

  setAiAvailable(available: boolean): void {
    this.aiAvailable = available;
  }

  isAiAvailable(): boolean {
    return this.aiAvailable;
  }

  resetDemoData(): void {
    this.db = createSeed(this.now());
    this.notifications = [];
    this.summaries = [];
    this.nextNotification = 1;
    this.nextSummary = 1;
    this.seedExtras();
  }

  private seedExtras(): void {
    const t = this.now();
    this.pushNotification('staff-1', 'NEW_REPORT', 'New report: CCTV', 'CCTV is broken in Building A, Level 1. Priority HIGH.', 'rep_103', t - 2 * 60 * 60_000);
    this.pushNotification('admin-1', 'NEW_REPORT', 'New report: CCTV', 'CCTV is broken in Building A, Level 1. Priority HIGH.', 'rep_103', t - 2 * 60 * 60_000);
    this.pushNotification('staff-1', 'NEW_REPORT', 'New report: Chair', 'Chair is broken in Building B, Level 2. Priority LOW.', 'rep_105', t - 60 * 60_000);
    this.pushNotification('admin-1', 'NEW_REPORT', 'New report: Chair', 'Chair is broken in Building B, Level 2. Priority LOW.', 'rep_105', t - 60 * 60_000);
    this.pushNotification('user-a', 'STATUS_CHANGED', 'Report update: Smartboard', 'Your report is now In progress.', 'rep_102', t - 25 * 60 * 60_000);
    this.pushNotification('user-a', 'STATUS_CHANGED', 'Report update: Air conditioner', 'Your report was resolved.', 'rep_107', t - 70 * 60 * 60_000);
    this.summaries.push(this.buildSummary(t - 7 * DAY, t - DAY, new Date(t - DAY).toISOString(), true, 'sum_0'));
  }

  // ---------------------------------------------------------------- plumbing

  private async delay(): Promise<void> {
    if (this.latencyMs > 0) await new Promise((r) => setTimeout(r, this.latencyMs));
  }

  private async call<T>(fn: () => T): Promise<T> {
    await this.delay();
    return fn();
  }

  setToken(token: string | null): void {
    this.token = token;
  }

  private currentUser(): SeedUser {
    const id = this.token ? this.sessions.get(this.token) : undefined;
    const user = id ? this.db.users.find((u) => u.id === id) : undefined;
    if (!user) throw new ApiError(401, 'UNAUTHORIZED', 'Your session has expired. Please sign in again.');
    return user;
  }

  private requireRole(user: SeedUser, ...roles: SeedUser['role'][]): void {
    if (!roles.includes(user.role)) {
      throw new ApiError(403, 'FORBIDDEN', 'Your role is not allowed to do this.');
    }
  }

  private toUser(u: SeedUser): User {
    return { id: u.id, name: u.name, email: u.email, role: u.role, ...(u.buildings ? { buildings: u.buildings } : {}) };
  }

  private toReport(r: SeedReport): Report {
    const item = this.db.inventory.find((i) => i.id === r.inventoryItemId)!;
    const owner = this.db.users.find((u) => u.id === r.ownerId);
    const staff = r.assignedTo ? this.db.users.find((u) => u.id === r.assignedTo) : undefined;
    const created = Date.parse(r.createdAt);
    const minutes = (iso: string | null) => (iso ? Math.max(0, Math.round((Date.parse(iso) - created) / 60_000)) : null);
    return {
      id: r.id,
      inventoryItem: { ...item },
      issueType: r.issueType,
      comment: r.comment,
      status: r.status,
      priority: r.priority,
      aiTriaged: r.aiTriaged,
      ownerId: r.ownerId,
      ownerName: owner?.name ?? 'Unknown',
      assignedTo: r.assignedTo,
      assignedToName: staff?.name ?? null,
      createdAt: r.createdAt,
      inspectedAt: r.inspectedAt,
      resolvedAt: r.resolvedAt,
      minutesToInspect: minutes(r.inspectedAt),
      minutesToResolve: minutes(r.resolvedAt),
    };
  }

  /** Reports the user is allowed to see (students: own, staff: assigned, admin: all). */
  private visibleReports(user: SeedUser): SeedReport[] {
    if (user.role === 'admin') return this.db.reports;
    if (user.role === 'staff') return this.db.reports.filter((r) => r.assignedTo === user.id);
    return this.db.reports.filter((r) => r.ownerId === user.id);
  }

  /** Same message for "does not exist" and "belongs to someone else" so IDs cannot be probed. */
  private findVisible(user: SeedUser, id: string): SeedReport {
    const found = this.visibleReports(user).find((r) => r.id === id);
    if (!found) throw new ApiError(404, 'NOT_FOUND', 'Report not found.');
    return found;
  }

  private routeToStaff(item: InventoryItem): string | null {
    const staff = this.db.users.find((u) => u.role === 'staff' && u.buildings?.includes(item.building));
    return staff?.id ?? null;
  }

  private pushNotification(userId: string, type: AppNotification['type'], title: string, body: string, reportId: string | null, at?: number): void {
    this.notifications.push({
      id: `ntf_${this.nextNotification++}`,
      userId,
      type,
      title,
      body,
      reportId,
      createdAt: new Date(at ?? this.now()).toISOString(),
      read: false,
    });
  }

  private validate(input: ReportInput): InventoryItem {
    const errors = validateReportInput(input);
    const item = input.inventoryItemId ? this.db.inventory.find((i) => i.id === input.inventoryItemId) : undefined;
    if (input.inventoryItemId && !item) errors.push({ field: 'inventoryItemId', message: 'This inventory item does not exist.' });
    else if (item && input.issueType === 'MISSING' && !item.canBeMissing) {
      errors.push({ field: 'issueType', message: `${item.name} cannot be reported as missing. Choose broken instead.` });
    }
    if (errors.length > 0) {
      throw new ApiError(400, 'VALIDATION_ERROR', 'The request contains invalid or missing fields.', errors);
    }
    return item!;
  }

  // ---------------------------------------------------------------- auth

  login(email: string, password: string): Promise<LoginResult> {
    return this.call(() => {
      const user = this.db.users.find((u) => u.email.toLowerCase() === email.trim().toLowerCase());
      if (!user || user.password !== password) {
        throw new ApiError(401, 'INVALID_CREDENTIALS', 'Wrong email or password.');
      }
      const token = `mock-${user.id}-${Math.random().toString(36).slice(2, 10)}`;
      this.sessions.set(token, user.id);
      return { token, user: this.toUser(user) };
    });
  }

  getMe(): Promise<User> {
    return this.call(() => this.toUser(this.currentUser()));
  }

  // ---------------------------------------------------------------- inventory

  listBuildings(): Promise<Building[]> {
    return this.call(() => {
      this.currentUser();
      return this.db.buildings.map((b) => ({ ...b, floors: [...b.floors], spaces: b.spaces.map((s) => ({ ...s })) }));
    });
  }

  listInventory(params: { building?: string; spaceId?: string } = {}): Promise<InventoryItem[]> {
    return this.call(() => {
      this.currentUser();
      return this.db.inventory
        .filter((i) => !params.building || i.building.toLowerCase() === params.building.toLowerCase())
        .filter((i) => !params.spaceId || i.spaceId === params.spaceId)
        .map((i) => ({ ...i }));
    });
  }

  // ---------------------------------------------------------------- reports

  listReports(query: ReportQuery = {}): Promise<Paged<Report>> {
    return this.call(() => {
      const user = this.currentUser();
      let list = this.visibleReports(user).filter(
        (r) =>
          (!query.status || r.status === query.status) &&
          (!query.priority || r.priority === query.priority) &&
          (!query.issueType || r.issueType === query.issueType),
      );
      const sort = query.sort ?? '-createdAt';
      const dir = sort.startsWith('-') ? -1 : 1;
      const key = sort.replace('-', '');
      list = [...list].sort((a, b) => {
        const primary =
          key === 'priority'
            ? (PRIORITY_RANK[a.priority] - PRIORITY_RANK[b.priority]) * dir
            : (Date.parse(a.createdAt) - Date.parse(b.createdAt)) * dir;
        return primary !== 0 ? primary : Date.parse(b.createdAt) - Date.parse(a.createdAt);
      });
      const perPage = Math.min(Math.max(query.perPage ?? 10, 1), 100);
      const page = Math.max(query.page ?? 1, 1);
      const items = list.slice((page - 1) * perPage, page * perPage).map((r) => this.toReport(r));
      return { items, meta: { total: list.length, page, perPage } };
    });
  }

  getReport(id: string): Promise<Report> {
    return this.call(() => this.toReport(this.findVisible(this.currentUser(), id)));
  }

  createReport(input: ReportInput): Promise<Report> {
    return this.call(() => {
      const user = this.currentUser();
      this.requireRole(user, 'student', 'admin');
      const item = this.validate(input);

      const duplicate = this.db.reports.find(
        (r) => r.ownerId === user.id && r.inventoryItemId === item.id && r.issueType === input.issueType && r.status !== 'RESOLVED',
      );
      if (duplicate) {
        throw new ApiError(409, 'CONFLICT', `You already have an open report for this item (${duplicate.id}).`);
      }

      const result = triage(item, this.aiAvailable);
      const assignedTo = this.routeToStaff(item);
      const report: SeedReport = {
        id: `rep_${this.db.nextReportNumber++}`,
        inventoryItemId: item.id,
        issueType: input.issueType,
        comment: input.comment?.trim() ? input.comment.trim() : null,
        status: 'PENDING',
        priority: result.priority,
        aiTriaged: result.aiTriaged,
        ownerId: user.id,
        assignedTo,
        createdAt: new Date(this.now()).toISOString(),
        inspectedAt: null,
        resolvedAt: null,
      };
      this.db.reports.push(report);

      const verb = input.issueType === 'BROKEN' ? 'is broken' : 'is missing';
      const title = `New report: ${item.name}`;
      const body = `${item.name} ${verb} in ${item.building}, ${item.location}. Priority ${result.priority}.`;
      if (assignedTo) {
        this.pushNotification(assignedTo, 'NEW_REPORT', title, body, report.id);
      }
      for (const admin of this.db.users.filter((u) => u.role === 'admin' && u.id !== user.id)) {
        this.pushNotification(admin.id, 'NEW_REPORT', title, body, report.id);
      }
      return this.toReport(report);
    });
  }

  updateReport(id: string, input: ReportInput): Promise<Report> {
    return this.call(() => {
      const user = this.currentUser();
      this.requireRole(user, 'student', 'admin');
      const report = this.findVisible(user, id);
      if (user.role === 'student' && report.status !== 'PENDING') {
        throw new ApiError(409, 'CONFLICT', 'Only reports that are still pending can be edited.');
      }
      const item = this.validate(input);
      if (item.id !== report.inventoryItemId) {
        const result = triage(item, this.aiAvailable);
        report.priority = result.priority;
        report.aiTriaged = result.aiTriaged;
        report.assignedTo = this.routeToStaff(item);
      }
      report.inventoryItemId = item.id;
      report.issueType = input.issueType;
      report.comment = input.comment?.trim() ? input.comment.trim() : null;
      return this.toReport(report);
    });
  }

  deleteReport(id: string): Promise<void> {
    return this.call(() => {
      const user = this.currentUser();
      this.requireRole(user, 'student', 'admin');
      const report = this.findVisible(user, id);
      if (user.role === 'student' && report.status !== 'PENDING') {
        throw new ApiError(409, 'CONFLICT', 'Only reports that are still pending can be withdrawn.');
      }
      this.db.reports = this.db.reports.filter((r) => r.id !== report.id);
      this.notifications = this.notifications.filter((n) => n.reportId !== report.id);
    });
  }

  updateStatus(id: string, status: ReportStatus): Promise<Report> {
    return this.call(() => {
      const user = this.currentUser();
      this.requireRole(user, 'staff', 'admin');
      const report = this.findVisible(user, id);
      if (NEXT_STATUS[report.status] !== status) {
        throw new ApiError(409, 'CONFLICT', `A ${labelOf(report.status)} report cannot move to ${labelOf(status)}.`);
      }
      const at = new Date(this.now()).toISOString();
      report.status = status;
      if (status === 'IN_PROGRESS') report.inspectedAt = at;
      if (status === 'RESOLVED') report.resolvedAt = at;
      const item = this.db.inventory.find((i) => i.id === report.inventoryItemId)!;
      this.pushNotification(
        report.ownerId,
        'STATUS_CHANGED',
        `Report update: ${item.name}`,
        status === 'IN_PROGRESS' ? 'Maintenance has started inspecting this issue.' : 'Your report was resolved.',
        report.id,
      );
      return this.toReport(report);
    });
  }

  // ---------------------------------------------------------------- metrics

  getMetrics(): Promise<Metrics> {
    return this.call(() => {
      const user = this.currentUser();
      this.requireRole(user, 'admin');
      return this.computeMetrics();
    });
  }

  private computeMetrics(): Metrics {
    const reports = this.db.reports.map((r) => this.toReport(r));
    const avg = (values: (number | null)[]) => {
      const nums = values.filter((v): v is number => v !== null);
      return nums.length === 0 ? null : Math.round((nums.reduce((a, b) => a + b, 0) / nums.length) * 10) / 10;
    };
    const byStatus: Record<ReportStatus, number> = { PENDING: 0, IN_PROGRESS: 0, RESOLVED: 0 };
    const open = new Map<string, number>();
    for (const b of new Set(this.db.inventory.map((i) => i.building))) open.set(b, 0);
    for (const r of reports) {
      byStatus[r.status] += 1;
      if (r.status !== 'RESOLVED') open.set(r.inventoryItem.building, (open.get(r.inventoryItem.building) ?? 0) + 1);
    }
    return {
      totalReports: reports.length,
      byStatus,
      averageMinutesToInspect: avg(reports.map((r) => r.minutesToInspect)),
      averageMinutesToResolve: avg(reports.map((r) => r.minutesToResolve)),
      openReportsByBuilding: [...open.entries()].map(([building, count]) => ({ building, open: count })).sort((a, b) => a.building.localeCompare(b.building)),
    };
  }

  // ---------------------------------------------------------------- notifications

  listNotifications(): Promise<AppNotification[]> {
    return this.call(() => {
      const user = this.currentUser();
      return this.notifications
        .filter((n) => n.userId === user.id)
        .sort((a, b) => Date.parse(b.createdAt) - Date.parse(a.createdAt))
        .map(({ userId: _userId, ...n }) => n);
    });
  }

  markNotificationRead(id: string): Promise<void> {
    return this.call(() => {
      const user = this.currentUser();
      const n = this.notifications.find((x) => x.id === id && x.userId === user.id);
      if (!n) throw new ApiError(404, 'NOT_FOUND', 'Notification not found.');
      n.read = true;
    });
  }

  markAllNotificationsRead(): Promise<void> {
    return this.call(() => {
      const user = this.currentUser();
      for (const n of this.notifications) if (n.userId === user.id) n.read = true;
    });
  }

  registerPushToken(_token: string): Promise<void> {
    return this.call(() => {
      this.currentUser();
    });
  }

  // ---------------------------------------------------------------- AI summaries (FR-10)

  listSummaries(): Promise<WeeklySummary[]> {
    return this.call(() => {
      this.requireRole(this.currentUser(), 'admin');
      return [...this.summaries].sort((a, b) => Date.parse(b.generatedAt) - Date.parse(a.generatedAt));
    });
  }

  generateSummary(): Promise<WeeklySummary> {
    return this.call(() => {
      this.requireRole(this.currentUser(), 'admin');
      const end = this.now();
      const summary = this.buildSummary(end - 7 * DAY, end, new Date(end).toISOString(), this.aiAvailable, `sum_${this.nextSummary++}`);
      this.summaries.push(summary);
      return summary;
    });
  }

  /** Stand-in for the GPT-4o-mini call. FR-10 text is derived from the data; the fallback is a plain template. */
  private buildSummary(start: number, end: number, generatedAt: string, ai: boolean, id: string): WeeklySummary {
    const inWeek = this.db.reports.filter((r) => Date.parse(r.createdAt) >= start && Date.parse(r.createdAt) <= end);
    const reports = inWeek.map((r) => this.toReport(r));
    const resolved = reports.filter((r) => r.status === 'RESOLVED').length;
    const open = reports.length - resolved;
    const totals = { reports: reports.length, resolved, open };

    const countBy = (key: (r: Report) => string) => {
      const m = new Map<string, number>();
      for (const r of reports) m.set(key(r), (m.get(key(r)) ?? 0) + 1);
      return [...m.entries()].sort((a, b) => b[1] - a[1]);
    };
    const topBuilding = countBy((r) => r.inventoryItem.building)[0];
    const topCategory = countBy((r) => r.inventoryItem.category)[0];
    const hazards = reports.filter((r) => r.inventoryItem.safetyCritical && r.status !== 'RESOLVED').length;
    const metrics = this.computeMetrics();

    const highlights: string[] = [];
    if (ai) {
      if (topBuilding) highlights.push(`${topBuilding[0]} had the most reports (${topBuilding[1]}). Check whether the same items keep failing there.`);
      if (topCategory) highlights.push(`"${topCategory[0]}" is the most reported category (${topCategory[1]} reports).`);
      highlights.push(hazards > 0 ? `${hazards} safety-critical issue${hazards === 1 ? ' is' : 's are'} still open and should be handled first.` : 'No safety-critical issues are open.');
      if (metrics.averageMinutesToResolve !== null) highlights.push(`Reports take about ${Math.round(metrics.averageMinutesToResolve / 60)} hours to resolve on average.`);
    } else {
      highlights.push('The AI service was unavailable, so this summary only lists the numbers.');
      highlights.push(`Open reports: ${open}. Resolved reports: ${resolved}.`);
    }

    const headline =
      reports.length === 0
        ? 'No reports were submitted this week.'
        : `${reports.length} report${reports.length === 1 ? '' : 's'} this week, ${resolved} resolved and ${open} still open.`;

    return {
      id,
      weekStart: new Date(start).toISOString(),
      weekEnd: new Date(end).toISOString(),
      generatedAt,
      source: ai ? 'AI' : 'FALLBACK',
      headline,
      highlights,
      totals,
    };
  }

  // ---------------------------------------------------------------- system

  getSystemStatus(): Promise<SystemStatus> {
    return this.call(() => {
      this.requireRole(this.currentUser(), 'admin');
      return { api: 'UP', aiTriage: this.aiAvailable ? 'UP' : 'DOWN' };
    });
  }
}

function labelOf(status: ReportStatus): string {
  return status === 'IN_PROGRESS' ? 'in progress' : status.toLowerCase();
}
