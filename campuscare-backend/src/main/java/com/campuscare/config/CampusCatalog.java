package com.campuscare.config;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.campuscare.domain.SpaceKind;

/**
 * The campus structure and inventory: six buildings, their levels, numbered rooms/halls, and room-appropriate items.
 * {@link DemoDataLoader} uses this for H2; Flyway migration V4 mirrors the exact same data for PostgreSQL.
 */
public final class CampusCatalog {
    private CampusCatalog() {}

    public enum RoomProfile {
        COMMON_AREA, CLASSROOM, SEMINAR, STUDY_ROOM, PRINT_ROOM, OFFICE,
        CONFERENCE, LAB, AUDITORIUM, CAFETERIA, CAFE, LOUNGE_LIBRARY, MEDICAL, CREATIVE, STORAGE
    }

    public record BuildingSpec(String name, String description, List<Integer> floors) {}

    public record SpaceSpec(String building, Integer floor, String name, SpaceKind kind, RoomProfile profile) {}

    public record ItemType(String name, String category, boolean safetyCritical, boolean canBeMissing, Set<RoomProfile> profiles) {
        public boolean standsIn(RoomProfile profile) {
            return profiles.contains(profile);
        }
    }

    public static List<BuildingSpec> buildings() {
        return List.of(
                new BuildingSpec("Building A", null, List.of(1, 2, 3, 4)),
                new BuildingSpec("Building B", null, List.of(0, 1, 2, 3)),
                new BuildingSpec("Building C", "Canteen", List.of(1, 2)),
                new BuildingSpec("Building D", null, List.of(0, 1, 2, 3, 4)),
                new BuildingSpec("Building E", null, List.of(0, 1, 2, 3, 4)),
                new BuildingSpec("Building L", "Library", List.of(0, 1, 2, 3)));
    }

    private static void addRooms(List<SpaceSpec> all, String building, int level, String label, SpaceKind kind, RoomProfile profile, String... codes) {
        for (String code : codes) {
            all.add(new SpaceSpec(building, level, code + " - " + label, kind, profile));
        }
    }

    /** Every place: each level's common area first, then all rooms and halls on each level. */
    public static List<SpaceSpec> spaces() {
        List<SpaceSpec> all = new ArrayList<>();
        for (BuildingSpec b : buildings()) {
            for (int level : b.floors()) all.add(new SpaceSpec(b.name(), level, "Level " + level, SpaceKind.AREA, RoomProfile.COMMON_AREA));
        }
        addRooms(all, "Building A", 1, "Classroom", SpaceKind.ROOM, RoomProfile.CLASSROOM, "A101", "A102", "A109", "A110");
        addRooms(all, "Building A", 1, "Center of Excellence in EU Studies", SpaceKind.ROOM, RoomProfile.OFFICE, "A104", "A105", "A106", "A107");
        addRooms(all, "Building A", 1, "Conference Room", SpaceKind.ROOM, RoomProfile.CONFERENCE, "A121");
        addRooms(all, "Building A", 1, "Marketing and Communications", SpaceKind.ROOM, RoomProfile.OFFICE, "A122", "A130", "A131", "A136");
        addRooms(all, "Building A", 1, "Admissions and Student Records", SpaceKind.ROOM, RoomProfile.OFFICE, "A123", "A124", "A125", "A129", "A132", "A133", "A134", "A135", "A140", "A141", "A142", "A143", "A144");
        addRooms(all, "Building A", 1, "Admissions & Marketing Office", SpaceKind.ROOM, RoomProfile.OFFICE, "A128");
        addRooms(all, "Building A", 1, "Finance and Accounting (Bursar)", SpaceKind.ROOM, RoomProfile.OFFICE, "A137", "A138", "A139");
        addRooms(all, "Building A", 2, "Classroom", SpaceKind.ROOM, RoomProfile.CLASSROOM, "A201", "A202", "A209", "A210");
        addRooms(all, "Building A", 2, "Print & Copy Room", SpaceKind.ROOM, RoomProfile.PRINT_ROOM, "A203");
        addRooms(all, "Building A", 2, "Seminar Room", SpaceKind.ROOM, RoomProfile.SEMINAR, "A204", "A205", "A206", "A207");
        addRooms(all, "Building A", 2, "Budget, Resource Planning & Quality Assurance", SpaceKind.ROOM, RoomProfile.OFFICE, "A220");
        addRooms(all, "Building A", 2, "Conference Room", SpaceKind.ROOM, RoomProfile.CONFERENCE, "A221");
        addRooms(all, "Building A", 2, "Office of Executive Vice Rector", SpaceKind.ROOM, RoomProfile.OFFICE, "A222");
        addRooms(all, "Building A", 2, "Office of Rector", SpaceKind.ROOM, RoomProfile.OFFICE, "A228");
        addRooms(all, "Building A", 2, "Office of Vice Rector of Academic Affairs", SpaceKind.ROOM, RoomProfile.OFFICE, "A231");
        addRooms(all, "Building A", 2, "Office of COO", SpaceKind.ROOM, RoomProfile.OFFICE, "A233");
        addRooms(all, "Building A", 2, "Faculty Affairs and Academic Administration", SpaceKind.ROOM, RoomProfile.OFFICE, "A234");
        addRooms(all, "Building A", 3, "Classroom", SpaceKind.ROOM, RoomProfile.CLASSROOM, "A301", "A302");
        addRooms(all, "Building A", 3, "Group Study Room", SpaceKind.ROOM, RoomProfile.STUDY_ROOM, "A303", "A304", "A305", "A306", "A307");
        addRooms(all, "Building A", 3, "Conference Room", SpaceKind.ROOM, RoomProfile.CONFERENCE, "A311", "A342");
        addRooms(all, "Building A", 3, "Executive Education", SpaceKind.ROOM, RoomProfile.OFFICE, "A312", "A313", "A316", "A317");
        addRooms(all, "Building A", 3, "ADA University Foundation", SpaceKind.ROOM, RoomProfile.OFFICE, "A314", "A315");
        addRooms(all, "Building A", 3, "College of Humanities and Sciences (CHS)", SpaceKind.ROOM, RoomProfile.OFFICE, "A319", "A320", "A321", "A322", "A323", "A324", "A325", "A326", "A327", "A329", "A330", "A331", "A332", "A333", "A334", "A335", "A336", "A337", "A338", "A339", "A340", "A341");
        addRooms(all, "Building A", 4, "Information Technologies and Services", SpaceKind.ROOM, RoomProfile.OFFICE, "A401", "A402", "A403");
        addRooms(all, "Building A", 4, "General Administrative Services", SpaceKind.ROOM, RoomProfile.OFFICE, "A421", "A422");
        addRooms(all, "Building A", 4, "Human Resources", SpaceKind.ROOM, RoomProfile.OFFICE, "A423", "A424");
        addRooms(all, "Building A", 4, "Finance and Accounting", SpaceKind.ROOM, RoomProfile.OFFICE, "A425", "A426");
        addRooms(all, "Building B", 0, "Center for Data Analytics Research (CEDAR)", SpaceKind.ROOM, RoomProfile.OFFICE, "B001", "B006");
        addRooms(all, "Building B", 0, "Classroom", SpaceKind.ROOM, RoomProfile.CLASSROOM, "B002", "B01", "B011", "B012", "B013", "B014");
        addRooms(all, "Building B", 0, "Medical Room", SpaceKind.ROOM, RoomProfile.MEDICAL, "B003");
        addRooms(all, "Building B", 0, "Transportation, Logistics and Security", SpaceKind.ROOM, RoomProfile.OFFICE, "B007");
        addRooms(all, "Building B", 0, "Copy & Print Room", SpaceKind.ROOM, RoomProfile.PRINT_ROOM, "B009");
        addRooms(all, "Building B", 0, "Lab", SpaceKind.ROOM, RoomProfile.LAB, "B015", "B024", "B025", "B026");
        addRooms(all, "Building B", 0, "Caspian Center for Energy and Environment (CCEE)", SpaceKind.ROOM, RoomProfile.OFFICE, "B017", "B018");
        addRooms(all, "Building B", 0, "Books & Bytes Cafeteria", SpaceKind.CAFETERIA, RoomProfile.CAFETERIA, "B030");
        addRooms(all, "Building B", 1, "Classroom", SpaceKind.ROOM, RoomProfile.CLASSROOM, "B101", "B102", "B103", "B104", "B105");
        addRooms(all, "Building B", 1, "Majlis Room", SpaceKind.ROOM, RoomProfile.CONFERENCE, "B110");
        addRooms(all, "Building B", 1, "Conference Room", SpaceKind.ROOM, RoomProfile.CONFERENCE, "B111");
        addRooms(all, "Building B", 1, "Student Services and Alumni Affairs", SpaceKind.ROOM, RoomProfile.OFFICE, "B112", "B113", "B114", "B115", "B116", "B118", "B119");
        addRooms(all, "Building B", 2, "Classroom", SpaceKind.ROOM, RoomProfile.CLASSROOM, "B201", "B202", "B203", "B204", "B205", "B206");
        addRooms(all, "Building B", 2, "School of IT and Engineering", SpaceKind.ROOM, RoomProfile.OFFICE, "B211", "B213", "B215", "B216", "B217", "B218", "B219", "B222", "B224");
        addRooms(all, "Building B", 2, "Admissions and Student Records", SpaceKind.ROOM, RoomProfile.OFFICE, "B212");
        addRooms(all, "Building B", 2, "Student Services and Alumni Affairs", SpaceKind.ROOM, RoomProfile.OFFICE, "B214");
        addRooms(all, "Building B", 2, "Print & Copy Room", SpaceKind.ROOM, RoomProfile.PRINT_ROOM, "B223");
        addRooms(all, "Building B", 3, "Classroom", SpaceKind.ROOM, RoomProfile.CLASSROOM, "B301", "B302", "B303", "B305", "B306", "B307");
        addRooms(all, "Building B", 3, "General Assembly", SpaceKind.ROOM, RoomProfile.CONFERENCE, "B310");
        addRooms(all, "Building B", 3, "School of IT and Engineering", SpaceKind.ROOM, RoomProfile.OFFICE, "B311", "B312", "B313", "B314", "B315", "B316", "B317", "B318", "B321", "B323");
        addRooms(all, "Building B", 3, "Print & Copy Room", SpaceKind.ROOM, RoomProfile.PRINT_ROOM, "B322");
        addRooms(all, "Building C", 1, "Auditorium", SpaceKind.AUDITORIUM, RoomProfile.AUDITORIUM, "C101");
        addRooms(all, "Building C", 1, "Green Room", SpaceKind.ROOM, RoomProfile.LOUNGE_LIBRARY, "C102");
        addRooms(all, "Building C", 1, "D'stresso Cafe", SpaceKind.COFFEE_SHOP, RoomProfile.CAFE, "C103");
        addRooms(all, "Building C", 1, "Divan Canteen", SpaceKind.CAFETERIA, RoomProfile.CAFETERIA, "C104");
        addRooms(all, "Building C", 1, "Guest Dining Room", SpaceKind.CAFETERIA, RoomProfile.CAFETERIA, "C105");
        addRooms(all, "Building C", 2, "Auditorium Balcony", SpaceKind.AUDITORIUM, RoomProfile.AUDITORIUM, "C201");
        addRooms(all, "Building C", 2, "ADA Innovation Center", SpaceKind.ROOM, RoomProfile.OFFICE, "C202");
        addRooms(all, "Building C", 2, "Undergraduate Student Government", SpaceKind.ROOM, RoomProfile.OFFICE, "C204");
        addRooms(all, "Building C", 2, "Group Study Room", SpaceKind.ROOM, RoomProfile.STUDY_ROOM, "C205");
        addRooms(all, "Building C", 2, "Music Room", SpaceKind.ROOM, RoomProfile.CREATIVE, "C206");
        addRooms(all, "Building C", 2, "Art & Creativity", SpaceKind.ROOM, RoomProfile.CREATIVE, "C207");
        addRooms(all, "Building D", 0, "Group Study Room", SpaceKind.ROOM, RoomProfile.STUDY_ROOM, "D007", "D008", "D009", "D010", "D011", "D012");
        addRooms(all, "Building D", 0, "Seminar Room", SpaceKind.ROOM, RoomProfile.SEMINAR, "D015", "D016", "D017", "D018", "D019", "D024", "D025", "D026", "D027");
        addRooms(all, "Building D", 0, "Print & Copy Room", SpaceKind.ROOM, RoomProfile.PRINT_ROOM, "D022");
        addRooms(all, "Building D", 1, "Copy & Print Room", SpaceKind.ROOM, RoomProfile.PRINT_ROOM, "D106");
        addRooms(all, "Building D", 1, "Classroom", SpaceKind.ROOM, RoomProfile.CLASSROOM, "D107", "D108", "D109");
        addRooms(all, "Building D", 1, "Beshik", SpaceKind.ROOM, RoomProfile.LOUNGE_LIBRARY, "D110");
        addRooms(all, "Building D", 1, "Group Study Room", SpaceKind.ROOM, RoomProfile.STUDY_ROOM, "D112", "D113", "D114");
        addRooms(all, "Building D", 1, "Legal Clinic", SpaceKind.ROOM, RoomProfile.OFFICE, "D115");
        addRooms(all, "Building D", 1, "Seminar Room", SpaceKind.ROOM, RoomProfile.SEMINAR, "D116", "D117", "D118", "D119", "D120");
        addRooms(all, "Building D", 1, "Computer Lab", SpaceKind.ROOM, RoomProfile.LAB, "D122");
        addRooms(all, "Building D", 1, "Student Academic Support Services and CHS", SpaceKind.ROOM, RoomProfile.OFFICE, "D123");
        addRooms(all, "Building D", 2, "Print & Copy Room", SpaceKind.ROOM, RoomProfile.PRINT_ROOM, "D206", "D222H");
        addRooms(all, "Building D", 2, "Classroom", SpaceKind.ROOM, RoomProfile.CLASSROOM, "D207", "D208", "D209");
        addRooms(all, "Building D", 2, "Group Study Room", SpaceKind.ROOM, RoomProfile.STUDY_ROOM, "D212", "D213", "D214", "D215");
        addRooms(all, "Building D", 2, "Seminar Room", SpaceKind.ROOM, RoomProfile.SEMINAR, "D216", "D217", "D218", "D219", "D220");
        addRooms(all, "Building D", 2, "Dean Suite (Education, Business & SPIA)", SpaceKind.ROOM, RoomProfile.OFFICE, "D222A");
        addRooms(all, "Building D", 2, "Student Academic Support Services", SpaceKind.ROOM, RoomProfile.OFFICE, "D222B");
        addRooms(all, "Building D", 2, "School of Education", SpaceKind.ROOM, RoomProfile.OFFICE, "D222C");
        addRooms(all, "Building D", 2, "School of Public and International Affairs (Dean Suite)", SpaceKind.ROOM, RoomProfile.OFFICE, "D222D");
        addRooms(all, "Building D", 2, "School of Business (Dean Suite)", SpaceKind.ROOM, RoomProfile.OFFICE, "D222F");
        addRooms(all, "Building D", 2, "Conference Room", SpaceKind.ROOM, RoomProfile.CONFERENCE, "D222I");
        addRooms(all, "Building D", 3, "Print & Copy Room", SpaceKind.ROOM, RoomProfile.PRINT_ROOM, "D306");
        addRooms(all, "Building D", 3, "School of Business", SpaceKind.ROOM, RoomProfile.OFFICE, "D307", "D308", "D312", "D313", "D314", "D317", "D319", "D323", "D324", "D326", "D328", "D330", "D332", "D334", "D336");
        addRooms(all, "Building D", 3, "School of Education", SpaceKind.ROOM, RoomProfile.OFFICE, "D309", "D310");
        addRooms(all, "Building D", 3, "School of Public and International Affairs", SpaceKind.ROOM, RoomProfile.OFFICE, "D311", "D315", "D316", "D318", "D320", "D321", "D325", "D326", "D327", "D329", "D331", "D333", "D335");
        addRooms(all, "Building D", 3, "Faculty Conference Room", SpaceKind.ROOM, RoomProfile.CONFERENCE, "D338");
        addRooms(all, "Building D", 3, "Faculty Lounge", SpaceKind.ROOM, RoomProfile.LOUNGE_LIBRARY, "D339");
        addRooms(all, "Building D", 4, "Faculty Lounge & Reading Room", SpaceKind.ROOM, RoomProfile.LOUNGE_LIBRARY, "D403");
        addRooms(all, "Building E", 0, "Lab", SpaceKind.ROOM, RoomProfile.LAB, "E001", "E002", "E003");
        addRooms(all, "Building E", 0, "Beans & Burgers Café", SpaceKind.COFFEE_SHOP, RoomProfile.CAFE, "E026");
        addRooms(all, "Building E", 0, "Va Presto Café", SpaceKind.COFFEE_SHOP, RoomProfile.CAFE, "E028");
        addRooms(all, "Building E", 1, "Medical Room", SpaceKind.ROOM, RoomProfile.MEDICAL, "E101");
        addRooms(all, "Building E", 1, "Print & Copy Room", SpaceKind.ROOM, RoomProfile.PRINT_ROOM, "E102");
        addRooms(all, "Building E", 1, "Seminar Room", SpaceKind.ROOM, RoomProfile.SEMINAR, "E103", "E104", "E105", "E106", "E107", "E110");
        addRooms(all, "Building E", 1, "Classroom", SpaceKind.ROOM, RoomProfile.CLASSROOM, "E111", "E112");
        addRooms(all, "Building E", 1, "Green Room", SpaceKind.ROOM, RoomProfile.LOUNGE_LIBRARY, "E121");
        addRooms(all, "Building E", 1, "Large Auditorium", SpaceKind.AUDITORIUM, RoomProfile.AUDITORIUM, "E125");
        addRooms(all, "Building E", 2, "ADA School", SpaceKind.ROOM, RoomProfile.OFFICE, "E201", "E208A", "E208B", "E208C", "E208D", "E208E");
        addRooms(all, "Building E", 2, "Print & Copy Room", SpaceKind.ROOM, RoomProfile.PRINT_ROOM, "E202");
        addRooms(all, "Building E", 2, "Seminar Room", SpaceKind.ROOM, RoomProfile.SEMINAR, "E203", "E204", "E205", "E206", "E207", "E210");
        addRooms(all, "Building E", 2, "Conference Room", SpaceKind.ROOM, RoomProfile.CONFERENCE, "E208G");
        addRooms(all, "Building E", 2, "Classroom", SpaceKind.ROOM, RoomProfile.CLASSROOM, "E211", "E212");
        addRooms(all, "Building E", 3, "College of Humanities and Sciences (ADA School, GenED)", SpaceKind.ROOM, RoomProfile.OFFICE, "E301", "E302", "E303", "E304", "E305", "E306", "E307", "E308", "E309", "E310", "E311", "E316", "E317", "E318", "E319", "E320", "E321", "E322", "E323", "E324", "E325", "E327");
        addRooms(all, "Building E", 3, "Print & Copy Room", SpaceKind.ROOM, RoomProfile.PRINT_ROOM, "E326");
        addRooms(all, "Building E", 3, "Conference Room", SpaceKind.ROOM, RoomProfile.CONFERENCE, "E328", "E334");
        addRooms(all, "Building E", 4, "College of Humanities and Sciences (ADA School, GenED)", SpaceKind.ROOM, RoomProfile.OFFICE, "E401");
        addRooms(all, "Building E", 4, "Print & Copy Room", SpaceKind.ROOM, RoomProfile.PRINT_ROOM, "E402");
        addRooms(all, "Building E", 4, "Seminar Room", SpaceKind.ROOM, RoomProfile.SEMINAR, "E403", "E404", "E405", "E406", "E407", "E410");
        addRooms(all, "Building E", 4, "Classroom", SpaceKind.ROOM, RoomProfile.CLASSROOM, "E411");
        addRooms(all, "Building E", 4, "Computer Lab", SpaceKind.ROOM, RoomProfile.LAB, "E412");
        addRooms(all, "Building E", 4, "ADA School Library", SpaceKind.ROOM, RoomProfile.LOUNGE_LIBRARY, "E420");
        addRooms(all, "Building L", 0, "Technical Services", SpaceKind.ROOM, RoomProfile.OFFICE, "L001");
        addRooms(all, "Building L", 0, "Print & Copy Room", SpaceKind.ROOM, RoomProfile.PRINT_ROOM, "L002");
        addRooms(all, "Building L", 0, "Storage", SpaceKind.ROOM, RoomProfile.STORAGE, "L003");
        addRooms(all, "Building L", 1, "Circulation Services", SpaceKind.ROOM, RoomProfile.OFFICE, "L101");
        addRooms(all, "Building L", 1, "Coffee Inn Library", SpaceKind.COFFEE_SHOP, RoomProfile.CAFE, "L102");
        addRooms(all, "Building L", 1, "Research and Instructional Services", SpaceKind.ROOM, RoomProfile.OFFICE, "L103");
        addRooms(all, "Building L", 1, "Director", SpaceKind.ROOM, RoomProfile.OFFICE, "L105");
        addRooms(all, "Building L", 1, "Librarian", SpaceKind.ROOM, RoomProfile.OFFICE, "L106");
        addRooms(all, "Building L", 2, "Group Study Room", SpaceKind.ROOM, RoomProfile.STUDY_ROOM, "L201", "L203");
        addRooms(all, "Building L", 2, "Seminar Room", SpaceKind.ROOM, RoomProfile.SEMINAR, "L202");
        addRooms(all, "Building L", 2, "Collections", SpaceKind.ROOM, RoomProfile.LOUNGE_LIBRARY, "L204");
        addRooms(all, "Building L", 2, "Reading Lounge", SpaceKind.ROOM, RoomProfile.LOUNGE_LIBRARY, "L205");
        addRooms(all, "Building L", 3, "Group Study Room", SpaceKind.ROOM, RoomProfile.STUDY_ROOM, "L301", "L303");
        addRooms(all, "Building L", 3, "Seminar Room", SpaceKind.ROOM, RoomProfile.SEMINAR, "L302");
        addRooms(all, "Building L", 3, "Collections", SpaceKind.ROOM, RoomProfile.LOUNGE_LIBRARY, "L304");
        addRooms(all, "Building L", 3, "Reading Lounge", SpaceKind.ROOM, RoomProfile.LOUNGE_LIBRARY, "L305");
        return List.copyOf(all);
    }

    /** The kinds of items, in the order the app shows them, with allowed room profiles and whether MISSING is valid. */
    public static List<ItemType> itemTypes() {
        return List.of(
                new ItemType("Sofa", "furniture", false, true, EnumSet.of(RoomProfile.COMMON_AREA, RoomProfile.CAFE, RoomProfile.LOUNGE_LIBRARY)),
                new ItemType("Chair", "furniture", false, true, EnumSet.of(RoomProfile.COMMON_AREA, RoomProfile.CLASSROOM, RoomProfile.SEMINAR, RoomProfile.STUDY_ROOM, RoomProfile.OFFICE, RoomProfile.CONFERENCE, RoomProfile.LAB, RoomProfile.AUDITORIUM, RoomProfile.CAFETERIA, RoomProfile.CAFE, RoomProfile.LOUNGE_LIBRARY, RoomProfile.MEDICAL, RoomProfile.CREATIVE)),
                new ItemType("Desk", "furniture", false, true, EnumSet.of(RoomProfile.COMMON_AREA, RoomProfile.CLASSROOM, RoomProfile.SEMINAR, RoomProfile.STUDY_ROOM, RoomProfile.PRINT_ROOM, RoomProfile.OFFICE, RoomProfile.CONFERENCE, RoomProfile.LAB, RoomProfile.CAFETERIA, RoomProfile.CAFE, RoomProfile.LOUNGE_LIBRARY, RoomProfile.MEDICAL, RoomProfile.CREATIVE)),
                new ItemType("Plug socket", "electrical", false, false, EnumSet.of(RoomProfile.COMMON_AREA, RoomProfile.CLASSROOM, RoomProfile.SEMINAR, RoomProfile.STUDY_ROOM, RoomProfile.PRINT_ROOM, RoomProfile.OFFICE, RoomProfile.CONFERENCE, RoomProfile.LAB, RoomProfile.AUDITORIUM, RoomProfile.CAFETERIA, RoomProfile.CAFE, RoomProfile.LOUNGE_LIBRARY, RoomProfile.MEDICAL, RoomProfile.CREATIVE, RoomProfile.STORAGE)),
                new ItemType("Window/Glass", "structure", false, false, EnumSet.of(RoomProfile.COMMON_AREA, RoomProfile.CLASSROOM, RoomProfile.SEMINAR, RoomProfile.STUDY_ROOM, RoomProfile.OFFICE, RoomProfile.CONFERENCE, RoomProfile.LAB, RoomProfile.CAFETERIA, RoomProfile.CAFE, RoomProfile.LOUNGE_LIBRARY, RoomProfile.MEDICAL, RoomProfile.CREATIVE)),
                new ItemType("Light", "lighting", false, false, EnumSet.of(RoomProfile.COMMON_AREA, RoomProfile.CLASSROOM, RoomProfile.SEMINAR, RoomProfile.STUDY_ROOM, RoomProfile.PRINT_ROOM, RoomProfile.OFFICE, RoomProfile.CONFERENCE, RoomProfile.LAB, RoomProfile.AUDITORIUM, RoomProfile.CAFETERIA, RoomProfile.CAFE, RoomProfile.LOUNGE_LIBRARY, RoomProfile.MEDICAL, RoomProfile.CREATIVE, RoomProfile.STORAGE)),
                new ItemType("Switch", "electrical", false, false, EnumSet.of(RoomProfile.COMMON_AREA, RoomProfile.CLASSROOM, RoomProfile.SEMINAR, RoomProfile.STUDY_ROOM, RoomProfile.PRINT_ROOM, RoomProfile.OFFICE, RoomProfile.CONFERENCE, RoomProfile.LAB, RoomProfile.AUDITORIUM, RoomProfile.CAFETERIA, RoomProfile.CAFE, RoomProfile.LOUNGE_LIBRARY, RoomProfile.MEDICAL, RoomProfile.CREATIVE, RoomProfile.STORAGE)),
                new ItemType("Whiteboard", "equipment", false, false, EnumSet.of(RoomProfile.CLASSROOM, RoomProfile.SEMINAR, RoomProfile.STUDY_ROOM, RoomProfile.LAB)),
                new ItemType("Smartboard", "equipment", false, false, EnumSet.of(RoomProfile.CLASSROOM, RoomProfile.SEMINAR, RoomProfile.CONFERENCE, RoomProfile.LAB, RoomProfile.AUDITORIUM)),
                new ItemType("Printer", "equipment", false, false, EnumSet.of(RoomProfile.PRINT_ROOM, RoomProfile.OFFICE)),
                new ItemType("Computer", "equipment", false, true, EnumSet.of(RoomProfile.LAB)),
                new ItemType("CCTV", "security", true, true, EnumSet.of(RoomProfile.COMMON_AREA, RoomProfile.CLASSROOM, RoomProfile.LAB, RoomProfile.AUDITORIUM, RoomProfile.CAFETERIA, RoomProfile.CAFE, RoomProfile.LOUNGE_LIBRARY, RoomProfile.STORAGE)),
                new ItemType("Air conditioner", "climate", false, false, EnumSet.of(RoomProfile.COMMON_AREA, RoomProfile.CLASSROOM, RoomProfile.SEMINAR, RoomProfile.STUDY_ROOM, RoomProfile.PRINT_ROOM, RoomProfile.OFFICE, RoomProfile.CONFERENCE, RoomProfile.LAB, RoomProfile.AUDITORIUM, RoomProfile.CAFETERIA, RoomProfile.CAFE, RoomProfile.LOUNGE_LIBRARY, RoomProfile.MEDICAL, RoomProfile.CREATIVE)),
                new ItemType("Microphone", "equipment", false, true, EnumSet.of(RoomProfile.CONFERENCE, RoomProfile.AUDITORIUM, RoomProfile.CREATIVE)));
    }

    /** Total inventory items placed across all buildings and rooms (3118). */
    public static int itemCount() {
        int total = 0;
        for (SpaceSpec s : spaces()) {
            for (ItemType t : itemTypes()) if (t.standsIn(s.profile())) total++;
        }
        return total;
    }
}
