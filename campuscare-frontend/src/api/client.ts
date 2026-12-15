import type {
  AppNotification,
  Building,
  InventoryItem,
  LoginResult,
  Metrics,
  Paged,
  Report,
  ReportInput,
  ReportQuery,
  ReportStatus,
  SystemStatus,
  User,
  WeeklySummary,
} from './types';

/**
 * Everything the UI needs from a backend. Two implementations exist:
 *  - MockApiClient (src/api/mock): in-memory demo data, used until the Spring Boot API is ready
 *  - HttpApiClient (src/api/http): calls the real REST API
 * Screens only ever use this interface (through useApi()), so switching is one environment variable.
 */
export interface ApiClient {
  readonly mode: 'mock' | 'http';

  /** Called by the auth layer after sign-in/sign-out so later requests carry the JWT. */
  setToken(token: string | null): void;

  login(email: string, password: string): Promise<LoginResult>;
  getMe(): Promise<User>;

  /** Every building with its floors and places (floor areas, auditoriums, cafeterias, coffee shops, rooms). */
  listBuildings(): Promise<Building[]>;
  /** All items (every page), optionally only those of one building and/or one place (see listBuildings). */
  listInventory(params?: { building?: string; spaceId?: string }): Promise<InventoryItem[]>;

  listReports(query?: ReportQuery): Promise<Paged<Report>>;
  getReport(id: string): Promise<Report>;
  createReport(input: ReportInput): Promise<Report>;
  updateReport(id: string, input: ReportInput): Promise<Report>;
  deleteReport(id: string): Promise<void>;
  updateStatus(id: string, status: ReportStatus): Promise<Report>;

  getMetrics(): Promise<Metrics>;

  listNotifications(): Promise<AppNotification[]>;
  markNotificationRead(id: string): Promise<void>;
  markAllNotificationsRead(): Promise<void>;
  registerPushToken(token: string): Promise<void>;

  listSummaries(): Promise<WeeklySummary[]>;
  generateSummary(): Promise<WeeklySummary>;

  getSystemStatus(): Promise<SystemStatus>;

  /** HTTP mode only: called when the server rejects the token (expired JWT) so the app can sign the user out. */
  setUnauthorizedHandler?(handler: (() => void) | null): void;

  /** Mock mode only: lets the demo simulate the AI service being down (FR-11). */
  setAiAvailable?(available: boolean): void;
  /** Mock mode only: whether the simulated AI service is currently up. */
  isAiAvailable?(): boolean;
  /** Mock mode only: restore the initial demo data. */
  resetDemoData?(): void;
}
