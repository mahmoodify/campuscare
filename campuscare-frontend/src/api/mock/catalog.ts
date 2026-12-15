import type { Building, InventoryItem, Space, SpaceType } from '../types';

/**
 * The campus structure for MOCK mode. It is the same data the backend creates (Flyway migration V4 and CampusCatalog.java):
 * six buildings, the floors, the special places and the kinds of items. Keep the three in step.
 *
 * Facts from the team: buildings A, B, C (canteen), D, E and L (library); the floors -1, 1, 2 and 3 in every building
 * except C, which has two floors; main auditoriums in E and C; cafeterias in B (floor -1), E (floor 1) and C (floor 1);
 * coffee shops in L and C; sofas, chairs, desks, plugs, windows, lights, switches, whiteboards, smartboards, printers,
 * CCTV and air conditioners in every building; microphones in some rooms (not placed yet, the rooms are not known).
 * Assumptions: C has the floors 1 and 2; the floors of the auditoriums and coffee shops are unknown (null).
 */

interface BuildingSpec {
  name: string;
  description: string | null;
  floors: number[];
}

interface SpaceSpec {
  building: string;
  floor: number | null;
  name: string;
  type: SpaceType;
}

interface ItemType {
  name: string;
  category: string;
  safetyCritical: boolean;
  /** Stands in the general area of every floor. */
  inAreas: boolean;
  /** Stands in auditoriums, cafeterias and coffee shops. */
  inHalls: boolean;
}

const FOUR_FLOORS = [-1, 1, 2, 3];

export const BUILDING_SPECS: BuildingSpec[] = [
  { name: 'Building A', description: null, floors: FOUR_FLOORS },
  { name: 'Building B', description: null, floors: FOUR_FLOORS },
  { name: 'Building C', description: 'Canteen', floors: [1, 2] },
  { name: 'Building D', description: null, floors: FOUR_FLOORS },
  { name: 'Building E', description: null, floors: FOUR_FLOORS },
  { name: 'Building L', description: 'Library', floors: FOUR_FLOORS },
];

const SPECIAL_PLACES: SpaceSpec[] = [
  { building: 'Building E', floor: null, name: 'Main auditorium', type: 'AUDITORIUM' },
  { building: 'Building C', floor: null, name: 'Main auditorium', type: 'AUDITORIUM' },
  { building: 'Building B', floor: -1, name: 'Cafeteria', type: 'CAFETERIA' },
  { building: 'Building E', floor: 1, name: 'Cafeteria', type: 'CAFETERIA' },
  { building: 'Building C', floor: 1, name: 'Cafeteria', type: 'CAFETERIA' },
  { building: 'Building L', floor: null, name: 'Coffee shop', type: 'COFFEE_SHOP' },
  { building: 'Building C', floor: null, name: 'Coffee shop', type: 'COFFEE_SHOP' },
];

/** In the order the app shows them. */
export const ITEM_TYPES: ItemType[] = [
  { name: 'Sofa', category: 'furniture', safetyCritical: false, inAreas: true, inHalls: false },
  { name: 'Chair', category: 'furniture', safetyCritical: false, inAreas: true, inHalls: true },
  { name: 'Desk', category: 'furniture', safetyCritical: false, inAreas: true, inHalls: true },
  { name: 'Plug socket', category: 'electrical', safetyCritical: false, inAreas: true, inHalls: true },
  { name: 'Window', category: 'structure', safetyCritical: false, inAreas: true, inHalls: true },
  { name: 'Light', category: 'lighting', safetyCritical: false, inAreas: true, inHalls: true },
  { name: 'Switch', category: 'electrical', safetyCritical: false, inAreas: true, inHalls: true },
  { name: 'Whiteboard', category: 'equipment', safetyCritical: false, inAreas: true, inHalls: false },
  { name: 'Smartboard', category: 'equipment', safetyCritical: false, inAreas: true, inHalls: false },
  { name: 'Printer', category: 'equipment', safetyCritical: false, inAreas: true, inHalls: false },
  { name: 'CCTV', category: 'security', safetyCritical: true, inAreas: true, inHalls: true },
  { name: 'Air conditioner', category: 'climate', safetyCritical: false, inAreas: true, inHalls: true },
  // only in some rooms, which are not known yet: not placed anywhere
  { name: 'Microphone', category: 'equipment', safetyCritical: false, inAreas: false, inHalls: false },
];

function labelOf(name: string, floor: number | null, type: SpaceType): string {
  return type === 'AREA' || floor === null ? name : `${name} (floor ${floor})`;
}

/** Same order as the backend: the general area of every floor first, then the special places. */
function allSpaceSpecs(): SpaceSpec[] {
  const areas: SpaceSpec[] = BUILDING_SPECS.flatMap((b) =>
    b.floors.map((floor) => ({ building: b.name, floor, name: `Floor ${floor}`, type: 'AREA' as const })),
  );
  return [...areas, ...SPECIAL_PLACES];
}

/** Display order of the places of one building: by floor (unknown last), the general area first, then by name. */
function compareSpaces(a: Space, b: Space): number {
  const fa = a.floor ?? Number.POSITIVE_INFINITY;
  const fb = b.floor ?? Number.POSITIVE_INFINITY;
  if (fa !== fb) return fa < fb ? -1 : 1;
  const areaA = a.type === 'AREA' ? 0 : 1;
  const areaB = b.type === 'AREA' ? 0 : 1;
  if (areaA !== areaB) return areaA - areaB;
  return a.name < b.name ? -1 : a.name > b.name ? 1 : 0;
}

export function buildCampus(): { buildings: Building[]; inventory: InventoryItem[] } {
  const buildings: Building[] = BUILDING_SPECS.map((b, i) => ({
    id: `bld_${i + 1}`,
    name: b.name,
    description: b.description,
    floors: [...b.floors].sort((x, y) => x - y),
    spaces: [],
  }));
  const inventory: InventoryItem[] = [];
  let spaceNumber = 0;
  let itemNumber = 0;

  for (const spec of allSpaceSpecs()) {
    const space: Space = {
      id: `sp_${++spaceNumber}`,
      name: spec.name,
      floor: spec.floor,
      type: spec.type,
      label: labelOf(spec.name, spec.floor, spec.type),
    };
    buildings.find((b) => b.name === spec.building)!.spaces.push(space);
    for (const t of ITEM_TYPES) {
      if (!(spec.type === 'AREA' ? t.inAreas : t.inHalls)) continue;
      inventory.push({
        id: `inv_${String(++itemNumber).padStart(3, '0')}`,
        name: t.name,
        category: t.category,
        building: spec.building,
        location: space.label,
        safetyCritical: t.safetyCritical,
        spaceId: space.id,
        floor: space.floor,
        space: space.name,
        spaceType: space.type,
      });
    }
  }
  for (const b of buildings) b.spaces.sort(compareSpaces);
  return { buildings, inventory };
}

/** Looks an item up by where it is, for the demo data and the tests. */
export function findItem(inventory: InventoryItem[], building: string, space: string, name: string): InventoryItem {
  const found = inventory.find((i) => i.building === building && i.space === space && i.name === name);
  if (!found) throw new Error(`No item ${name} in ${building}, ${space}`);
  return found;
}
