import type { ApiClient } from './client';
import {
  ApiError,
  type AppNotification,
  type Building,
  type InventoryItem,
  type LoginResult,
  type Metrics,
  type Paged,
  type Report,
  type ReportInput,
  type ReportQuery,
  type ReportStatus,
  type SystemStatus,
  type User,
  type WeeklySummary,
} from './types';

type Json = Record<string, any>;

/**
 * Client for the real Spring Boot REST API (see docs/API_CONTRACT.md).
 * Every response uses the envelope { success, message, data, meta } or { success: false, error: { code, message, details } }.
 */
export class HttpApiClient implements ApiClient {
  readonly mode = 'http' as const;

  private token: string | null = null;
  private unauthorizedHandler: (() => void) | null = null;

  constructor(
    private baseUrl: string,
    private timeoutMs = 15_000,
  ) {
    this.baseUrl = baseUrl.replace(/\/+$/, '');
  }

  setToken(token: string | null): void {
    this.token = token;
  }

  setUnauthorizedHandler(handler: (() => void) | null): void {
    this.unauthorizedHandler = handler;
  }

  private async request(method: string, path: string, body?: unknown, query?: Record<string, string | number | undefined>): Promise<{ data: any; meta?: any }> {
    const pairs: string[] = [];
    for (const [key, value] of Object.entries(query ?? {})) {
      if (value !== undefined && value !== '') pairs.push(`${encodeURIComponent(key)}=${encodeURIComponent(String(value))}`);
    }
    const url = `${this.baseUrl}${path}${pairs.length > 0 ? `?${pairs.join('&')}` : ''}`;

    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), this.timeoutMs);
    let response: Response;
    try {
      response = await fetch(url, {
        method,
        headers: {
          Accept: 'application/json',
          ...(body !== undefined ? { 'Content-Type': 'application/json' } : {}),
          ...(this.token ? { Authorization: `Bearer ${this.token}` } : {}),
        },
        body: body !== undefined ? JSON.stringify(body) : undefined,
        signal: controller.signal,
      });
    } catch (error) {
      const timedOut = error instanceof Error && error.name === 'AbortError';
      throw new ApiError(0, timedOut ? 'TIMEOUT' : 'NETWORK_ERROR', timedOut ? 'The server took too long to answer. Try again.' : 'Cannot reach the server. Check your connection and try again.');
    } finally {
      clearTimeout(timer);
    }

    let payload: Json | null = null;
    try {
      payload = (await response.json()) as Json;
    } catch {
      payload = null;
    }

    if (!response.ok || payload?.success === false) {
      const err = payload?.error ?? {};
      if (response.status === 401 && this.token && err.code !== 'INVALID_CREDENTIALS') this.unauthorizedHandler?.();
      throw new ApiError(response.status, err.code ?? 'ERROR', err.message ?? `Request failed (${response.status}).`, err.details ?? []);
    }
    return { data: payload?.data, meta: payload?.meta };
  }

  // ---------------------------------------------------------------- auth

  async login(email: string, password: string): Promise<LoginResult> {
    const { data } = await this.request('POST', '/auth/login', { email, password });
    return { token: data.token, user: normalizeUser(data.user) };
  }

  async getMe(): Promise<User> {
    const { data } = await this.request('GET', '/me');
    return normalizeUser(data);
  }

  // ---------------------------------------------------------------- inventory

  async listBuildings(): Promise<Building[]> {
    const { data } = await this.request('GET', '/buildings');
    return (data as Json[]).map(normalizeBuilding);
  }

  /** The server pages its lists (at most 100 per page), so this asks page after page until it has everything. */
  async listInventory(params: { building?: string; spaceId?: string } = {}): Promise<InventoryItem[]> {
    const all: InventoryItem[] = [];
    for (let page = 1; page <= 50; page++) {
      const { data, meta } = await this.request('GET', '/inventory-items', undefined, {
        building: params.building,
        space: params.spaceId,
        perPage: 100,
        page,
      });
      const rows = (data as Json[]).map(normalizeItem);
      all.push(...rows);
      if (rows.length === 0 || all.length >= (meta?.total ?? all.length)) break;
    }
    return all;
  }

  // ---------------------------------------------------------------- reports

  async listReports(query: ReportQuery = {}): Promise<Paged<Report>> {
    const { data, meta } = await this.request('GET', '/reports', undefined, { ...query });
    const items = (data as Json[]).map(normalizeReport);
    return { items, meta: { total: meta?.total ?? items.length, page: meta?.page ?? 1, perPage: meta?.perPage ?? items.length } };
  }

  async getReport(id: string): Promise<Report> {
    const { data } = await this.request('GET', `/reports/${encodeURIComponent(id)}`);
    return normalizeReport(data);
  }

  async createReport(input: ReportInput): Promise<Report> {
    const { data } = await this.request('POST', '/reports', cleanInput(input));
    return normalizeReport(data);
  }

  async updateReport(id: string, input: ReportInput): Promise<Report> {
    const { data } = await this.request('PUT', `/reports/${encodeURIComponent(id)}`, cleanInput(input));
    return normalizeReport(data);
  }

  async deleteReport(id: string): Promise<void> {
    await this.request('DELETE', `/reports/${encodeURIComponent(id)}`);
  }

  async updateStatus(id: string, status: ReportStatus): Promise<Report> {
    const { data } = await this.request('PUT', `/reports/${encodeURIComponent(id)}/status`, { status });
    return normalizeReport(data);
  }

  // ---------------------------------------------------------------- metrics

  async getMetrics(): Promise<Metrics> {
    const { data } = await this.request('GET', '/metrics/maintenance');
    return {
      totalReports: data.totalReports ?? 0,
      byStatus: { PENDING: 0, IN_PROGRESS: 0, RESOLVED: 0, ...(data.byStatus ?? {}) },
      averageMinutesToInspect: data.averageMinutesToInspect ?? null,
      averageMinutesToResolve: data.averageMinutesToResolve ?? null,
      openReportsByBuilding: data.openReportsByBuilding ?? [],
    };
  }

  // ---------------------------------------------------------------- notifications

  async listNotifications(): Promise<AppNotification[]> {
    const { data } = await this.request('GET', '/notifications');
    return data as AppNotification[];
  }

  async markNotificationRead(id: string): Promise<void> {
    await this.request('PUT', `/notifications/${encodeURIComponent(id)}/read`);
  }

  async markAllNotificationsRead(): Promise<void> {
    await this.request('PUT', '/notifications/read-all');
  }

  async registerPushToken(token: string): Promise<void> {
    await this.request('PUT', '/me/push-token', { token });
  }

  // ---------------------------------------------------------------- AI summaries

  async listSummaries(): Promise<WeeklySummary[]> {
    const { data } = await this.request('GET', '/summaries');
    return data as WeeklySummary[];
  }

  async generateSummary(): Promise<WeeklySummary> {
    const { data } = await this.request('POST', '/summaries/generate');
    return data as WeeklySummary;
  }

  // ---------------------------------------------------------------- system

  async getSystemStatus(): Promise<SystemStatus> {
    const { data } = await this.request('GET', '/system/status');
    return { api: data.api ?? 'UP', aiTriage: data.aiTriage ?? 'UP' };
  }
}

// -------------------------------------------------------------------- helpers

function cleanInput(input: ReportInput): Json {
  const comment = input.comment?.trim();
  return { inventoryItemId: input.inventoryItemId, issueType: input.issueType, ...(comment ? { comment } : {}) };
}

function normalizeUser(u: Json): User {
  return {
    id: String(u.id),
    name: u.name ?? '',
    email: u.email ?? '',
    role: String(u.role).toLowerCase() as User['role'],
    ...(Array.isArray(u.buildings) ? { buildings: u.buildings } : {}),
  };
}

export function normalizeItem(i: Json): InventoryItem {
  return {
    id: String(i.id),
    name: i.name,
    category: i.category ?? 'other',
    building: i.building,
    location: i.location ?? '',
    safetyCritical: Boolean(i.safetyCritical),
    canBeMissing: i.canBeMissing !== undefined ? Boolean(i.canBeMissing) : true,
    spaceId: i.spaceId != null ? String(i.spaceId) : '',
    floor: typeof i.floor === 'number' ? i.floor : null,
    space: i.space ?? i.location ?? '',
    spaceType: i.spaceType ?? 'AREA',
  };
}

export function normalizeBuilding(b: Json): Building {
  const spaces = (Array.isArray(b.spaces) ? b.spaces : []).map((s: Json) => ({
    id: String(s.id),
    name: s.name,
    floor: typeof s.floor === 'number' ? s.floor : null,
    type: s.type ?? 'AREA',
    label: s.label ?? s.name,
  }));
  return {
    id: String(b.id),
    name: b.name,
    description: b.description ?? null,
    floors: Array.isArray(b.floors) ? b.floors.map(Number) : [],
    spaces,
  };
}

/** Fills optional fields so older or leaner server responses still work. */
export function normalizeReport(r: Json): Report {
  return {
    id: r.id,
    inventoryItem: normalizeItem(r.inventoryItem),
    issueType: r.issueType,
    comment: r.comment ?? null,
    status: r.status,
    priority: r.priority,
    aiTriaged: r.aiTriaged ?? true,
    ownerId: r.ownerId,
    ownerName: r.ownerName ?? r.ownerId,
    assignedTo: r.assignedTo ?? null,
    assignedToName: r.assignedToName ?? r.assignedTo ?? null,
    createdAt: r.createdAt,
    inspectedAt: r.inspectedAt ?? null,
    resolvedAt: r.resolvedAt ?? null,
    minutesToInspect: r.minutesToInspect ?? null,
    minutesToResolve: r.minutesToResolve ?? null,
  };
}
