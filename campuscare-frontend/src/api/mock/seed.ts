import type { Building, InventoryItem, IssueType, Priority, ReportStatus, Role } from '../types';
import { buildCampus, findItem } from './catalog';

/**
 * Demo data for MOCK mode: the campus (see catalog.ts), six accounts and seven reports in different states.
 * It mirrors what the backend loads (DemoDataLoader) and is generated relative to "now" so the dashboard always looks current.
 */

export interface SeedUser {
  id: string;
  name: string;
  email: string;
  password: string;
  role: Role;
  buildings?: string[];
}

export interface SeedReport {
  id: string;
  inventoryItemId: string;
  issueType: IssueType;
  comment: string | null;
  status: ReportStatus;
  priority: Priority;
  aiTriaged: boolean;
  ownerId: string;
  assignedTo: string | null;
  createdAt: string;
  inspectedAt: string | null;
  resolvedAt: string | null;
}

export interface SeedData {
  users: SeedUser[];
  buildings: Building[];
  inventory: InventoryItem[];
  reports: SeedReport[];
  nextReportNumber: number;
}

export const DEMO_PASSWORD = 'campus123';

const MIN = 60_000;
const HOUR = 60 * MIN;

export function createSeed(now: number = Date.now()): SeedData {
  const ago = (ms: number) => new Date(now - ms).toISOString();

  const users: SeedUser[] = [
    { id: 'user-a', name: 'Aysel Student', email: 'student.a@campus.edu', password: DEMO_PASSWORD, role: 'student' },
    { id: 'user-b', name: 'Bakhtiyar Student', email: 'student.b@campus.edu', password: DEMO_PASSWORD, role: 'student' },
    { id: 'staff-1', name: 'Farid Maintenance', email: 'staff.1@campus.edu', password: DEMO_PASSWORD, role: 'staff', buildings: ['Building A', 'Building B', 'Building C', 'Building D', 'Building E', 'Building L'] },
    { id: 'staff-2', name: 'Leyla Maintenance', email: 'staff.2@campus.edu', password: DEMO_PASSWORD, role: 'staff', buildings: ['Building C'] },
    { id: 'staff-3', name: 'Murad Maintenance', email: 'staff.3@campus.edu', password: DEMO_PASSWORD, role: 'staff', buildings: ['Building D', 'Building E', 'Building L'] },
    { id: 'admin-1', name: 'Admin Office', email: 'admin@campus.edu', password: DEMO_PASSWORD, role: 'admin' },
  ];

  const { buildings, inventory } = buildCampus();
  const item = (building: string, space: string, name: string) => findItem(inventory, building, space, name).id;

  const reports: SeedReport[] = [
    {
      id: 'rep_101', inventoryItemId: item('Building A', 'Level 2', 'Light'), issueType: 'BROKEN', comment: 'Flickers all the time',
      status: 'PENDING', priority: 'MEDIUM', aiTriaged: true, ownerId: 'user-a', assignedTo: 'staff-1',
      createdAt: ago(5 * HOUR), inspectedAt: null, resolvedAt: null,
    },
    {
      id: 'rep_102', inventoryItemId: item('Building B', 'B101 - Classroom', 'Smartboard'), issueType: 'BROKEN', comment: 'The screen stays black',
      status: 'IN_PROGRESS', priority: 'MEDIUM', aiTriaged: true, ownerId: 'user-a', assignedTo: 'staff-1',
      createdAt: ago(26 * HOUR), inspectedAt: ago(25 * HOUR + 30 * MIN), resolvedAt: null,
    },
    {
      id: 'rep_103', inventoryItemId: item('Building A', 'Level 1', 'CCTV'), issueType: 'BROKEN', comment: 'Camera feed is offline',
      status: 'PENDING', priority: 'HIGH', aiTriaged: true, ownerId: 'user-b', assignedTo: 'staff-1',
      createdAt: ago(2 * HOUR), inspectedAt: null, resolvedAt: null,
    },
    {
      id: 'rep_104', inventoryItemId: item('Building C', 'C205 - Group Study Room', 'Whiteboard'), issueType: 'BROKEN', comment: 'Marker tray is cracked',
      status: 'RESOLVED', priority: 'MEDIUM', aiTriaged: true, ownerId: 'user-b', assignedTo: 'staff-1',
      createdAt: ago(52 * HOUR), inspectedAt: ago(51 * HOUR + 15 * MIN), resolvedAt: ago(48 * HOUR + 30 * MIN),
    },
    {
      id: 'rep_105', inventoryItemId: item('Building B', 'Level 2', 'Chair'), issueType: 'BROKEN', comment: null,
      status: 'PENDING', priority: 'LOW', aiTriaged: true, ownerId: 'user-b', assignedTo: 'staff-1',
      createdAt: ago(1 * HOUR), inspectedAt: null, resolvedAt: null,
    },
    {
      id: 'rep_106', inventoryItemId: item('Building C', 'Level 2', 'CCTV'), issueType: 'BROKEN', comment: 'Lens cover is damaged',
      status: 'IN_PROGRESS', priority: 'HIGH', aiTriaged: true, ownerId: 'user-b', assignedTo: 'staff-1',
      createdAt: ago(8 * HOUR), inspectedAt: ago(7 * HOUR), resolvedAt: null,
    },
    {
      id: 'rep_107', inventoryItemId: item('Building B', 'Level 3', 'Air conditioner'), issueType: 'BROKEN', comment: 'It only blows warm air',
      status: 'RESOLVED', priority: 'MEDIUM', aiTriaged: false, ownerId: 'user-a', assignedTo: 'staff-1',
      createdAt: ago(74 * HOUR), inspectedAt: ago(72 * HOUR), resolvedAt: ago(70 * HOUR),
    },
  ];

  return { users, buildings, inventory, reports, nextReportNumber: 108 };
}
