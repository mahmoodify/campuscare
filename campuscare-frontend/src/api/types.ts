/**
 * Data types shared by the UI and both API clients (mock and HTTP).
 * They follow the REST contract in docs/API_CONTRACT.md, which extends the
 * Assignment 2 API prototype (docs/API.md in that project).
 */

export type Role = 'student' | 'staff' | 'admin';
export type ReportStatus = 'PENDING' | 'IN_PROGRESS' | 'RESOLVED';
export type Priority = 'HIGH' | 'MEDIUM' | 'LOW';
export type IssueType = 'BROKEN' | 'MISSING';

export interface User {
  id: string;
  name: string;
  email: string;
  role: Role;
  /** Staff only: the buildings this person is responsible for (FR-03). */
  buildings?: string[];
}

/** AREA = the general area of a floor ("Floor 2"). ROOM is reserved for numbered rooms that will be added later. */
export type SpaceType = 'AREA' | 'ROOM' | 'AUDITORIUM' | 'CAFETERIA' | 'COFFEE_SHOP';

/** A place in a building: the general area of a floor, an auditorium, a cafeteria, a coffee shop, later the rooms. */
export interface Space {
  id: string;
  /** "Floor 2", "Cafeteria", "Main auditorium" */
  name: string;
  /** null when the floor is not known (the auditoriums and coffee shops, for now). */
  floor: number | null;
  type: SpaceType;
  /** The name with its floor: "Cafeteria (floor -1)". */
  label: string;
}

export interface Building {
  id: string;
  /** "Building A" */
  name: string;
  /** "Canteen" or "Library" where that applies, otherwise null. */
  description: string | null;
  /** Sorted floor numbers, for example [-1, 1, 2, 3]. */
  floors: number[];
  spaces: Space[];
}

export interface InventoryItem {
  id: string;
  name: string;
  category: string;
  building: string;
  /** Readable place: "Floor 2", "Cafeteria (floor -1)". */
  location: string;
  safetyCritical: boolean;
  canBeMissing: boolean;
  spaceId: string;
  floor: number | null;
  space: string;
  spaceType: SpaceType;
}

export interface ReportItemSummary {
  id: string;
  name: string;
  category: string;
  building: string;
  location: string;
  safetyCritical: boolean;
  canBeMissing: boolean;
  spaceId: string;
  floor: number | null;
  space: string;
  spaceType: SpaceType;
}

export interface Report {
  id: string;
  inventoryItem: ReportItemSummary;
  issueType: IssueType;
  comment: string | null;
  status: ReportStatus;
  priority: Priority;
  /** true when the AI triage service set the priority, false when the default was used (FR-11). */
  aiTriaged: boolean;
  ownerId: string;
  ownerName: string;
  assignedTo: string | null;
  assignedToName: string | null;
  createdAt: string;
  inspectedAt: string | null;
  resolvedAt: string | null;
  /** Elapsed minutes from createdAt (FR-05, FR-06). */
  minutesToInspect: number | null;
  minutesToResolve: number | null;
}

export interface ReportInput {
  inventoryItemId: string;
  issueType: IssueType;
  comment?: string | null;
}

export interface ReportQuery {
  status?: ReportStatus;
  priority?: Priority;
  issueType?: IssueType;
  sort?: 'createdAt' | '-createdAt' | 'priority' | '-priority';
  page?: number;
  perPage?: number;
}

export interface PageMeta {
  total: number;
  page: number;
  perPage: number;
}

export interface Paged<T> {
  items: T[];
  meta: PageMeta;
}

export interface Metrics {
  totalReports: number;
  byStatus: Record<ReportStatus, number>;
  averageMinutesToInspect: number | null;
  averageMinutesToResolve: number | null;
  openReportsByBuilding: { building: string; open: number }[];
}

export type NotificationType = 'NEW_REPORT' | 'STATUS_CHANGED';

export interface AppNotification {
  id: string;
  type: NotificationType;
  title: string;
  body: string;
  reportId: string | null;
  createdAt: string;
  read: boolean;
}

export interface WeeklySummary {
  id: string;
  weekStart: string;
  weekEnd: string;
  generatedAt: string;
  /** "AI" = written by the language model, "FALLBACK" = template used because the AI service was down. */
  source: 'AI' | 'FALLBACK';
  headline: string;
  highlights: string[];
  totals: { reports: number; resolved: number; open: number };
}

export interface SystemStatus {
  api: 'UP' | 'DOWN';
  aiTriage: 'UP' | 'DOWN';
}

export interface LoginResult {
  token: string;
  user: User;
}

export class ApiError extends Error {
  status: number;
  code: string;
  details: { field: string; message: string }[];

  constructor(status: number, code: string, message: string, details: { field: string; message: string }[] = []) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.details = details;
  }
}
