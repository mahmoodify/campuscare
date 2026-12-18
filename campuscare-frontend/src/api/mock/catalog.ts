import type { Building, InventoryItem, Space, SpaceType } from '../types';

/**
 * The campus structure for MOCK mode. Mirrors CampusCatalog.java and Flyway migration V4:
 * six buildings, their levels, numbered rooms/halls, room-appropriate items, and canBeMissing flags.
 */

export type RoomProfile =
  | 'COMMON_AREA'
  | 'CLASSROOM'
  | 'SEMINAR'
  | 'STUDY_ROOM'
  | 'PRINT_ROOM'
  | 'OFFICE'
  | 'CONFERENCE'
  | 'LAB'
  | 'AUDITORIUM'
  | 'CAFETERIA'
  | 'CAFE'
  | 'LOUNGE_LIBRARY'
  | 'MEDICAL'
  | 'CREATIVE'
  | 'STORAGE';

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
  profile: RoomProfile;
}

interface RoomGroup {
  building: string;
  level: number;
  codes: string[];
  label: string;
  type: SpaceType;
  profile: RoomProfile;
}

export interface ItemType {
  name: string;
  category: string;
  safetyCritical: boolean;
  canBeMissing: boolean;
  profiles: RoomProfile[];
}

export const BUILDING_SPECS: BuildingSpec[] = [
  { name: 'Building A', description: null, floors: [1, 2, 3, 4] },
  { name: 'Building B', description: null, floors: [0, 1, 2, 3] },
  { name: 'Building C', description: 'Canteen', floors: [1, 2] },
  { name: 'Building D', description: null, floors: [0, 1, 2, 3, 4] },
  { name: 'Building E', description: null, floors: [0, 1, 2, 3, 4] },
  { name: 'Building L', description: 'Library', floors: [0, 1, 2, 3] },
];

const ROOM_GROUPS: RoomGroup[] = [
  { building: 'Building A', level: 1, codes: ['A101', 'A102', 'A109', 'A110'], label: 'Classroom', type: 'ROOM', profile: 'CLASSROOM' },
  { building: 'Building A', level: 1, codes: ['A104', 'A105', 'A106', 'A107'], label: 'Center of Excellence in EU Studies', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building A', level: 1, codes: ['A121'], label: 'Conference Room', type: 'ROOM', profile: 'CONFERENCE' },
  { building: 'Building A', level: 1, codes: ['A122', 'A130', 'A131', 'A136'], label: 'Marketing and Communications', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building A', level: 1, codes: ['A123', 'A124', 'A125', 'A129', 'A132', 'A133', 'A134', 'A135', 'A140', 'A141', 'A142', 'A143', 'A144'], label: 'Admissions and Student Records', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building A', level: 1, codes: ['A128'], label: 'Admissions & Marketing Office', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building A', level: 1, codes: ['A137', 'A138', 'A139'], label: 'Finance and Accounting (Bursar)', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building A', level: 2, codes: ['A201', 'A202', 'A209', 'A210'], label: 'Classroom', type: 'ROOM', profile: 'CLASSROOM' },
  { building: 'Building A', level: 2, codes: ['A203'], label: 'Print & Copy Room', type: 'ROOM', profile: 'PRINT_ROOM' },
  { building: 'Building A', level: 2, codes: ['A204', 'A205', 'A206', 'A207'], label: 'Seminar Room', type: 'ROOM', profile: 'SEMINAR' },
  { building: 'Building A', level: 2, codes: ['A220'], label: 'Budget, Resource Planning & Quality Assurance', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building A', level: 2, codes: ['A221'], label: 'Conference Room', type: 'ROOM', profile: 'CONFERENCE' },
  { building: 'Building A', level: 2, codes: ['A222'], label: 'Office of Executive Vice Rector', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building A', level: 2, codes: ['A228'], label: 'Office of Rector', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building A', level: 2, codes: ['A231'], label: 'Office of Vice Rector of Academic Affairs', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building A', level: 2, codes: ['A233'], label: 'Office of COO', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building A', level: 2, codes: ['A234'], label: 'Faculty Affairs and Academic Administration', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building A', level: 3, codes: ['A301', 'A302'], label: 'Classroom', type: 'ROOM', profile: 'CLASSROOM' },
  { building: 'Building A', level: 3, codes: ['A303', 'A304', 'A305', 'A306', 'A307'], label: 'Group Study Room', type: 'ROOM', profile: 'STUDY_ROOM' },
  { building: 'Building A', level: 3, codes: ['A311', 'A342'], label: 'Conference Room', type: 'ROOM', profile: 'CONFERENCE' },
  { building: 'Building A', level: 3, codes: ['A312', 'A313', 'A316', 'A317'], label: 'Executive Education', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building A', level: 3, codes: ['A314', 'A315'], label: 'ADA University Foundation', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building A', level: 3, codes: ['A319', 'A320', 'A321', 'A322', 'A323', 'A324', 'A325', 'A326', 'A327', 'A329', 'A330', 'A331', 'A332', 'A333', 'A334', 'A335', 'A336', 'A337', 'A338', 'A339', 'A340', 'A341'], label: 'College of Humanities and Sciences (CHS)', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building A', level: 4, codes: ['A401', 'A402', 'A403'], label: 'Information Technologies and Services', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building A', level: 4, codes: ['A421', 'A422'], label: 'General Administrative Services', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building A', level: 4, codes: ['A423', 'A424'], label: 'Human Resources', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building A', level: 4, codes: ['A425', 'A426'], label: 'Finance and Accounting', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building B', level: 0, codes: ['B001', 'B006'], label: 'Center for Data Analytics Research (CEDAR)', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building B', level: 0, codes: ['B002', 'B01', 'B011', 'B012', 'B013', 'B014'], label: 'Classroom', type: 'ROOM', profile: 'CLASSROOM' },
  { building: 'Building B', level: 0, codes: ['B003'], label: 'Medical Room', type: 'ROOM', profile: 'MEDICAL' },
  { building: 'Building B', level: 0, codes: ['B007'], label: 'Transportation, Logistics and Security', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building B', level: 0, codes: ['B009'], label: 'Copy & Print Room', type: 'ROOM', profile: 'PRINT_ROOM' },
  { building: 'Building B', level: 0, codes: ['B015', 'B024', 'B025', 'B026'], label: 'Lab', type: 'ROOM', profile: 'LAB' },
  { building: 'Building B', level: 0, codes: ['B017', 'B018'], label: 'Caspian Center for Energy and Environment (CCEE)', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building B', level: 0, codes: ['B030'], label: 'Books & Bytes Cafeteria', type: 'CAFETERIA', profile: 'CAFETERIA' },
  { building: 'Building B', level: 1, codes: ['B101', 'B102', 'B103', 'B104', 'B105'], label: 'Classroom', type: 'ROOM', profile: 'CLASSROOM' },
  { building: 'Building B', level: 1, codes: ['B110'], label: 'Majlis Room', type: 'ROOM', profile: 'CONFERENCE' },
  { building: 'Building B', level: 1, codes: ['B111'], label: 'Conference Room', type: 'ROOM', profile: 'CONFERENCE' },
  { building: 'Building B', level: 1, codes: ['B112', 'B113', 'B114', 'B115', 'B116', 'B118', 'B119'], label: 'Student Services and Alumni Affairs', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building B', level: 2, codes: ['B201', 'B202', 'B203', 'B204', 'B205', 'B206'], label: 'Classroom', type: 'ROOM', profile: 'CLASSROOM' },
  { building: 'Building B', level: 2, codes: ['B211', 'B213', 'B215', 'B216', 'B217', 'B218', 'B219', 'B222', 'B224'], label: 'School of IT and Engineering', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building B', level: 2, codes: ['B212'], label: 'Admissions and Student Records', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building B', level: 2, codes: ['B214'], label: 'Student Services and Alumni Affairs', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building B', level: 2, codes: ['B223'], label: 'Print & Copy Room', type: 'ROOM', profile: 'PRINT_ROOM' },
  { building: 'Building B', level: 3, codes: ['B301', 'B302', 'B303', 'B305', 'B306', 'B307'], label: 'Classroom', type: 'ROOM', profile: 'CLASSROOM' },
  { building: 'Building B', level: 3, codes: ['B310'], label: 'General Assembly', type: 'ROOM', profile: 'CONFERENCE' },
  { building: 'Building B', level: 3, codes: ['B311', 'B312', 'B313', 'B314', 'B315', 'B316', 'B317', 'B318', 'B321', 'B323'], label: 'School of IT and Engineering', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building B', level: 3, codes: ['B322'], label: 'Print & Copy Room', type: 'ROOM', profile: 'PRINT_ROOM' },
  { building: 'Building C', level: 1, codes: ['C101'], label: 'Auditorium', type: 'AUDITORIUM', profile: 'AUDITORIUM' },
  { building: 'Building C', level: 1, codes: ['C102'], label: 'Green Room', type: 'ROOM', profile: 'LOUNGE_LIBRARY' },
  { building: 'Building C', level: 1, codes: ['C103'], label: 'D\'stresso Cafe', type: 'COFFEE_SHOP', profile: 'CAFE' },
  { building: 'Building C', level: 1, codes: ['C104'], label: 'Divan Canteen', type: 'CAFETERIA', profile: 'CAFETERIA' },
  { building: 'Building C', level: 1, codes: ['C105'], label: 'Guest Dining Room', type: 'CAFETERIA', profile: 'CAFETERIA' },
  { building: 'Building C', level: 2, codes: ['C201'], label: 'Auditorium Balcony', type: 'AUDITORIUM', profile: 'AUDITORIUM' },
  { building: 'Building C', level: 2, codes: ['C202'], label: 'ADA Innovation Center', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building C', level: 2, codes: ['C204'], label: 'Undergraduate Student Government', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building C', level: 2, codes: ['C205'], label: 'Group Study Room', type: 'ROOM', profile: 'STUDY_ROOM' },
  { building: 'Building C', level: 2, codes: ['C206'], label: 'Music Room', type: 'ROOM', profile: 'CREATIVE' },
  { building: 'Building C', level: 2, codes: ['C207'], label: 'Art & Creativity', type: 'ROOM', profile: 'CREATIVE' },
  { building: 'Building D', level: 0, codes: ['D007', 'D008', 'D009', 'D010', 'D011', 'D012'], label: 'Group Study Room', type: 'ROOM', profile: 'STUDY_ROOM' },
  { building: 'Building D', level: 0, codes: ['D015', 'D016', 'D017', 'D018', 'D019', 'D024', 'D025', 'D026', 'D027'], label: 'Seminar Room', type: 'ROOM', profile: 'SEMINAR' },
  { building: 'Building D', level: 0, codes: ['D022'], label: 'Print & Copy Room', type: 'ROOM', profile: 'PRINT_ROOM' },
  { building: 'Building D', level: 1, codes: ['D106'], label: 'Copy & Print Room', type: 'ROOM', profile: 'PRINT_ROOM' },
  { building: 'Building D', level: 1, codes: ['D107', 'D108', 'D109'], label: 'Classroom', type: 'ROOM', profile: 'CLASSROOM' },
  { building: 'Building D', level: 1, codes: ['D110'], label: 'Beshik', type: 'ROOM', profile: 'LOUNGE_LIBRARY' },
  { building: 'Building D', level: 1, codes: ['D112', 'D113', 'D114'], label: 'Group Study Room', type: 'ROOM', profile: 'STUDY_ROOM' },
  { building: 'Building D', level: 1, codes: ['D115'], label: 'Legal Clinic', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building D', level: 1, codes: ['D116', 'D117', 'D118', 'D119', 'D120'], label: 'Seminar Room', type: 'ROOM', profile: 'SEMINAR' },
  { building: 'Building D', level: 1, codes: ['D122'], label: 'Computer Lab', type: 'ROOM', profile: 'LAB' },
  { building: 'Building D', level: 1, codes: ['D123'], label: 'Student Academic Support Services and CHS', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building D', level: 2, codes: ['D206', 'D222H'], label: 'Print & Copy Room', type: 'ROOM', profile: 'PRINT_ROOM' },
  { building: 'Building D', level: 2, codes: ['D207', 'D208', 'D209'], label: 'Classroom', type: 'ROOM', profile: 'CLASSROOM' },
  { building: 'Building D', level: 2, codes: ['D212', 'D213', 'D214', 'D215'], label: 'Group Study Room', type: 'ROOM', profile: 'STUDY_ROOM' },
  { building: 'Building D', level: 2, codes: ['D216', 'D217', 'D218', 'D219', 'D220'], label: 'Seminar Room', type: 'ROOM', profile: 'SEMINAR' },
  { building: 'Building D', level: 2, codes: ['D222A'], label: 'Dean Suite (Education, Business & SPIA)', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building D', level: 2, codes: ['D222B'], label: 'Student Academic Support Services', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building D', level: 2, codes: ['D222C'], label: 'School of Education', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building D', level: 2, codes: ['D222D'], label: 'School of Public and International Affairs (Dean Suite)', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building D', level: 2, codes: ['D222F'], label: 'School of Business (Dean Suite)', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building D', level: 2, codes: ['D222I'], label: 'Conference Room', type: 'ROOM', profile: 'CONFERENCE' },
  { building: 'Building D', level: 3, codes: ['D306'], label: 'Print & Copy Room', type: 'ROOM', profile: 'PRINT_ROOM' },
  { building: 'Building D', level: 3, codes: ['D307', 'D308', 'D312', 'D313', 'D314', 'D317', 'D319', 'D323', 'D324', 'D326', 'D328', 'D330', 'D332', 'D334', 'D336'], label: 'School of Business', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building D', level: 3, codes: ['D309', 'D310'], label: 'School of Education', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building D', level: 3, codes: ['D311', 'D315', 'D316', 'D318', 'D320', 'D321', 'D325', 'D326', 'D327', 'D329', 'D331', 'D333', 'D335'], label: 'School of Public and International Affairs', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building D', level: 3, codes: ['D338'], label: 'Faculty Conference Room', type: 'ROOM', profile: 'CONFERENCE' },
  { building: 'Building D', level: 3, codes: ['D339'], label: 'Faculty Lounge', type: 'ROOM', profile: 'LOUNGE_LIBRARY' },
  { building: 'Building D', level: 4, codes: ['D403'], label: 'Faculty Lounge & Reading Room', type: 'ROOM', profile: 'LOUNGE_LIBRARY' },
  { building: 'Building E', level: 0, codes: ['E001', 'E002', 'E003'], label: 'Lab', type: 'ROOM', profile: 'LAB' },
  { building: 'Building E', level: 0, codes: ['E026'], label: 'Beans & Burgers Café', type: 'COFFEE_SHOP', profile: 'CAFE' },
  { building: 'Building E', level: 0, codes: ['E028'], label: 'Va Presto Café', type: 'COFFEE_SHOP', profile: 'CAFE' },
  { building: 'Building E', level: 1, codes: ['E101'], label: 'Medical Room', type: 'ROOM', profile: 'MEDICAL' },
  { building: 'Building E', level: 1, codes: ['E102'], label: 'Print & Copy Room', type: 'ROOM', profile: 'PRINT_ROOM' },
  { building: 'Building E', level: 1, codes: ['E103', 'E104', 'E105', 'E106', 'E107', 'E110'], label: 'Seminar Room', type: 'ROOM', profile: 'SEMINAR' },
  { building: 'Building E', level: 1, codes: ['E111', 'E112'], label: 'Classroom', type: 'ROOM', profile: 'CLASSROOM' },
  { building: 'Building E', level: 1, codes: ['E121'], label: 'Green Room', type: 'ROOM', profile: 'LOUNGE_LIBRARY' },
  { building: 'Building E', level: 1, codes: ['E125'], label: 'Large Auditorium', type: 'AUDITORIUM', profile: 'AUDITORIUM' },
  { building: 'Building E', level: 2, codes: ['E201', 'E208A', 'E208B', 'E208C', 'E208D', 'E208E'], label: 'ADA School', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building E', level: 2, codes: ['E202'], label: 'Print & Copy Room', type: 'ROOM', profile: 'PRINT_ROOM' },
  { building: 'Building E', level: 2, codes: ['E203', 'E204', 'E205', 'E206', 'E207', 'E210'], label: 'Seminar Room', type: 'ROOM', profile: 'SEMINAR' },
  { building: 'Building E', level: 2, codes: ['E208G'], label: 'Conference Room', type: 'ROOM', profile: 'CONFERENCE' },
  { building: 'Building E', level: 2, codes: ['E211', 'E212'], label: 'Classroom', type: 'ROOM', profile: 'CLASSROOM' },
  { building: 'Building E', level: 3, codes: ['E301', 'E302', 'E303', 'E304', 'E305', 'E306', 'E307', 'E308', 'E309', 'E310', 'E311', 'E316', 'E317', 'E318', 'E319', 'E320', 'E321', 'E322', 'E323', 'E324', 'E325', 'E327'], label: 'College of Humanities and Sciences (ADA School, GenED)', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building E', level: 3, codes: ['E326'], label: 'Print & Copy Room', type: 'ROOM', profile: 'PRINT_ROOM' },
  { building: 'Building E', level: 3, codes: ['E328', 'E334'], label: 'Conference Room', type: 'ROOM', profile: 'CONFERENCE' },
  { building: 'Building E', level: 4, codes: ['E401'], label: 'College of Humanities and Sciences (ADA School, GenED)', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building E', level: 4, codes: ['E402'], label: 'Print & Copy Room', type: 'ROOM', profile: 'PRINT_ROOM' },
  { building: 'Building E', level: 4, codes: ['E403', 'E404', 'E405', 'E406', 'E407', 'E410'], label: 'Seminar Room', type: 'ROOM', profile: 'SEMINAR' },
  { building: 'Building E', level: 4, codes: ['E411'], label: 'Classroom', type: 'ROOM', profile: 'CLASSROOM' },
  { building: 'Building E', level: 4, codes: ['E412'], label: 'Computer Lab', type: 'ROOM', profile: 'LAB' },
  { building: 'Building E', level: 4, codes: ['E420'], label: 'ADA School Library', type: 'ROOM', profile: 'LOUNGE_LIBRARY' },
  { building: 'Building L', level: 0, codes: ['L001'], label: 'Technical Services', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building L', level: 0, codes: ['L002'], label: 'Print & Copy Room', type: 'ROOM', profile: 'PRINT_ROOM' },
  { building: 'Building L', level: 0, codes: ['L003'], label: 'Storage', type: 'ROOM', profile: 'STORAGE' },
  { building: 'Building L', level: 1, codes: ['L101'], label: 'Circulation Services', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building L', level: 1, codes: ['L102'], label: 'Coffee Inn Library', type: 'COFFEE_SHOP', profile: 'CAFE' },
  { building: 'Building L', level: 1, codes: ['L103'], label: 'Research and Instructional Services', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building L', level: 1, codes: ['L105'], label: 'Director', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building L', level: 1, codes: ['L106'], label: 'Librarian', type: 'ROOM', profile: 'OFFICE' },
  { building: 'Building L', level: 2, codes: ['L201', 'L203'], label: 'Group Study Room', type: 'ROOM', profile: 'STUDY_ROOM' },
  { building: 'Building L', level: 2, codes: ['L202'], label: 'Seminar Room', type: 'ROOM', profile: 'SEMINAR' },
  { building: 'Building L', level: 2, codes: ['L204'], label: 'Collections', type: 'ROOM', profile: 'LOUNGE_LIBRARY' },
  { building: 'Building L', level: 2, codes: ['L205'], label: 'Reading Lounge', type: 'ROOM', profile: 'LOUNGE_LIBRARY' },
  { building: 'Building L', level: 3, codes: ['L301', 'L303'], label: 'Group Study Room', type: 'ROOM', profile: 'STUDY_ROOM' },
  { building: 'Building L', level: 3, codes: ['L302'], label: 'Seminar Room', type: 'ROOM', profile: 'SEMINAR' },
  { building: 'Building L', level: 3, codes: ['L304'], label: 'Collections', type: 'ROOM', profile: 'LOUNGE_LIBRARY' },
  { building: 'Building L', level: 3, codes: ['L305'], label: 'Reading Lounge', type: 'ROOM', profile: 'LOUNGE_LIBRARY' },
];

/** In the order the app shows them. */
export const ITEM_TYPES: ItemType[] = [
  { name: 'Sofa', category: 'furniture', safetyCritical: false, canBeMissing: true, profiles: ['COMMON_AREA', 'CAFE', 'LOUNGE_LIBRARY'] },
  { name: 'Chair', category: 'furniture', safetyCritical: false, canBeMissing: true, profiles: ['COMMON_AREA', 'CLASSROOM', 'SEMINAR', 'STUDY_ROOM', 'OFFICE', 'CONFERENCE', 'LAB', 'AUDITORIUM', 'CAFETERIA', 'CAFE', 'LOUNGE_LIBRARY', 'MEDICAL', 'CREATIVE'] },
  { name: 'Desk', category: 'furniture', safetyCritical: false, canBeMissing: true, profiles: ['COMMON_AREA', 'CLASSROOM', 'SEMINAR', 'STUDY_ROOM', 'PRINT_ROOM', 'OFFICE', 'CONFERENCE', 'LAB', 'CAFETERIA', 'CAFE', 'LOUNGE_LIBRARY', 'MEDICAL', 'CREATIVE'] },
  { name: 'Plug socket', category: 'electrical', safetyCritical: false, canBeMissing: false, profiles: ['COMMON_AREA', 'CLASSROOM', 'SEMINAR', 'STUDY_ROOM', 'PRINT_ROOM', 'OFFICE', 'CONFERENCE', 'LAB', 'AUDITORIUM', 'CAFETERIA', 'CAFE', 'LOUNGE_LIBRARY', 'MEDICAL', 'CREATIVE', 'STORAGE'] },
  { name: 'Window/Glass', category: 'structure', safetyCritical: false, canBeMissing: false, profiles: ['COMMON_AREA', 'CLASSROOM', 'SEMINAR', 'STUDY_ROOM', 'OFFICE', 'CONFERENCE', 'LAB', 'CAFETERIA', 'CAFE', 'LOUNGE_LIBRARY', 'MEDICAL', 'CREATIVE'] },
  { name: 'Light', category: 'lighting', safetyCritical: false, canBeMissing: false, profiles: ['COMMON_AREA', 'CLASSROOM', 'SEMINAR', 'STUDY_ROOM', 'PRINT_ROOM', 'OFFICE', 'CONFERENCE', 'LAB', 'AUDITORIUM', 'CAFETERIA', 'CAFE', 'LOUNGE_LIBRARY', 'MEDICAL', 'CREATIVE', 'STORAGE'] },
  { name: 'Switch', category: 'electrical', safetyCritical: false, canBeMissing: false, profiles: ['COMMON_AREA', 'CLASSROOM', 'SEMINAR', 'STUDY_ROOM', 'PRINT_ROOM', 'OFFICE', 'CONFERENCE', 'LAB', 'AUDITORIUM', 'CAFETERIA', 'CAFE', 'LOUNGE_LIBRARY', 'MEDICAL', 'CREATIVE', 'STORAGE'] },
  { name: 'Whiteboard', category: 'equipment', safetyCritical: false, canBeMissing: false, profiles: ['CLASSROOM', 'SEMINAR', 'STUDY_ROOM', 'LAB'] },
  { name: 'Smartboard', category: 'equipment', safetyCritical: false, canBeMissing: false, profiles: ['CLASSROOM', 'SEMINAR', 'CONFERENCE', 'LAB', 'AUDITORIUM'] },
  { name: 'Printer', category: 'equipment', safetyCritical: false, canBeMissing: false, profiles: ['PRINT_ROOM', 'OFFICE'] },
  { name: 'Computer', category: 'equipment', safetyCritical: false, canBeMissing: true, profiles: ['LAB'] },
  { name: 'CCTV', category: 'security', safetyCritical: true, canBeMissing: true, profiles: ['COMMON_AREA', 'CLASSROOM', 'LAB', 'AUDITORIUM', 'CAFETERIA', 'CAFE', 'LOUNGE_LIBRARY', 'STORAGE'] },
  { name: 'Air conditioner', category: 'climate', safetyCritical: false, canBeMissing: false, profiles: ['COMMON_AREA', 'CLASSROOM', 'SEMINAR', 'STUDY_ROOM', 'PRINT_ROOM', 'OFFICE', 'CONFERENCE', 'LAB', 'AUDITORIUM', 'CAFETERIA', 'CAFE', 'LOUNGE_LIBRARY', 'MEDICAL', 'CREATIVE'] },
  { name: 'Microphone', category: 'equipment', safetyCritical: false, canBeMissing: true, profiles: ['CONFERENCE', 'AUDITORIUM', 'CREATIVE'] },
];

function labelOf(name: string, floor: number | null, type: SpaceType): string {
  return type === 'AREA' || floor === null ? name : `${name} (Level ${floor})`;
}

function allSpaceSpecs(): SpaceSpec[] {
  const areas: SpaceSpec[] = BUILDING_SPECS.flatMap((b) =>
    b.floors.map((floor) => ({ building: b.name, floor, name: `Level ${floor}`, type: 'AREA' as const, profile: 'COMMON_AREA' as const })),
  );
  const rooms: SpaceSpec[] = ROOM_GROUPS.flatMap((g) =>
    g.codes.map((code) => ({
      building: g.building,
      floor: g.level,
      name: `${code} - ${g.label}`,
      type: g.type,
      profile: g.profile,
    })),
  );
  return [...areas, ...rooms];
}

/** Display order of the places of one building: by level (unknown last), the general area first, then by name. */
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
      if (!t.profiles.includes(spec.profile)) continue;
      inventory.push({
        id: `inv_${String(++itemNumber).padStart(4, '0')}`,
        name: t.name,
        category: t.category,
        building: spec.building,
        location: space.label,
        safetyCritical: t.safetyCritical,
        canBeMissing: t.canBeMissing,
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
