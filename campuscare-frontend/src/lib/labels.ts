import type { Building, InventoryItem, IssueType, Priority, ReportStatus, Role, Space, SpaceType } from '@/api/types';
import type { Tone } from '@/theme/tokens';

/** Names of icons from Ionicons (the set bundled with @expo/vector-icons). */
export type IconName = string;

export interface Meta {
  label: string;
  icon: IconName;
  tone: Tone;
}

export const STATUS_META: Record<ReportStatus, Meta> = {
  PENDING: { label: 'Pending', icon: 'time-outline', tone: 'neutral' },
  IN_PROGRESS: { label: 'In progress', icon: 'construct-outline', tone: 'info' },
  RESOLVED: { label: 'Resolved', icon: 'checkmark-circle-outline', tone: 'success' },
};

export const PRIORITY_META: Record<Priority, Meta> = {
  HIGH: { label: 'High priority', icon: 'alert-circle', tone: 'danger' },
  MEDIUM: { label: 'Medium priority', icon: 'remove-circle-outline', tone: 'warning' },
  LOW: { label: 'Low priority', icon: 'arrow-down-circle-outline', tone: 'neutral' },
};

export const ISSUE_META: Record<IssueType, Meta & { help: string }> = {
  BROKEN: { label: 'Broken', icon: 'build-outline', tone: 'warning', help: 'It is there but damaged or not working' },
  MISSING: { label: 'Missing', icon: 'help-circle-outline', tone: 'info', help: 'It should be here but it is gone' },
};

export const ROLE_LABEL: Record<Role, string> = {
  student: 'Student',
  staff: 'Maintenance staff',
  admin: 'Administrator',
};

export const STATUS_ORDER: ReportStatus[] = ['PENDING', 'IN_PROGRESS', 'RESOLVED'];

/** The next step in the workflow (FR-04) and the button text that moves a report there. */
export const NEXT_STEP: Record<ReportStatus, { status: ReportStatus; label: string; icon: IconName } | null> = {
  PENDING: { status: 'IN_PROGRESS', label: 'Start inspection', icon: 'play-circle-outline' },
  IN_PROGRESS: { status: 'RESOLVED', label: 'Mark as resolved', icon: 'checkmark-done-outline' },
  RESOLVED: null,
};

/** Picks a clear icon for an item so students can recognise it without reading (FR-01). */
export function itemIcon(item: Pick<InventoryItem, 'name' | 'category'>): IconName {
  const name = item.name.toLowerCase();
  if (name.includes('smartboard')) return 'tv-outline';
  if (name.includes('sofa') || name.includes('couch')) return 'bed-outline';
  if (name.includes('desk') || name.includes('table')) return 'browsers-outline';
  if (name.includes('plug') || name.includes('socket')) return 'flash-outline';
  if (name.includes('switch')) return 'toggle-outline';
  if (name.includes('window')) return 'grid-outline';
  if (name.includes('cctv') || name.includes('camera')) return 'videocam-outline';
  if (name.includes('printer')) return 'print-outline';
  if (name.includes('computer')) return 'desktop-outline';
  if (name.includes('air conditioner') || name === 'ac') return 'snow-outline';
  if (name.includes('microphone')) return 'mic-outline';
  if (name.includes('exit')) return 'exit-outline';
  if (name.includes('extinguisher')) return 'flame-outline';
  if (name.includes('projector')) return 'videocam-outline';
  if (name.includes('whiteboard') || name.includes('board')) return 'easel-outline';
  if (name.includes('microscope') || name.includes('laboratory')) return 'flask-outline';
  if (name.includes('fountain') || name.includes('water')) return 'water-outline';
  if (name.includes('stair') || name.includes('handrail')) return 'footsteps-outline';
  if (name.includes('light') || name.includes('lamp')) return 'bulb-outline';
  switch (item.category) {
    case 'lighting':
      return 'bulb-outline';
    case 'fire-safety':
      return 'flame-outline';
    case 'plumbing':
      return 'water-outline';
    case 'structure':
      return 'home-outline';
    case 'equipment':
      return 'hardware-chip-outline';
    case 'furniture':
      return 'cube-outline';
    case 'electrical':
      return 'flash-outline';
    case 'security':
      return 'videocam-outline';
    case 'climate':
      return 'snow-outline';
    default:
      return 'cube-outline';
  }
}

/** What a place is, for its icon and the line under its name. */
export const SPACE_META: Record<SpaceType, { icon: IconName; help: string }> = {
  AREA: { icon: 'walk-outline', help: 'Corridors and common areas' },
  ROOM: { icon: 'enter-outline', help: 'Room' },
  AUDITORIUM: { icon: 'people-outline', help: 'Main auditorium' },
  CAFETERIA: { icon: 'restaurant-outline', help: 'Cafeteria' },
  COFFEE_SHOP: { icon: 'cafe-outline', help: 'Coffee shop' },
};

/** Level number -> text: 0 -> "Level 0", 2 -> "Level 2". */
export function floorLabel(floor: number): string {
  return `Level ${floor}`;
}

/** The icon of a building tile: the library and the canteen have their own. */
export function buildingIcon(building: Pick<Building, 'description'>): IconName {
  if (building.description === 'Library') return 'library-outline';
  if (building.description === 'Canteen') return 'restaurant-outline';
  return 'business-outline';
}

/** The places of a building that belong to one floor, or (floor = null) the places whose floor is not known. */
export function spacesOnFloor(building: Pick<Building, 'spaces'>, floor: number | null): Space[] {
  return building.spaces.filter((s) => s.floor === floor);
}

/** "Building A" -> "A" for the compact building buttons. */
export function buildingShort(building: string): string {
  const match = building.match(/(\w)\s*$/);
  return match ? match[1]!.toUpperCase() : building.slice(0, 1).toUpperCase();
}

export function homeRoute(role: Role): '/student' | '/staff' | '/admin' {
  return role === 'student' ? '/student' : role === 'staff' ? '/staff' : '/admin';
}
