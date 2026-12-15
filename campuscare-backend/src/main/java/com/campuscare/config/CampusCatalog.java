package com.campuscare.config;

import com.campuscare.domain.SpaceKind;
import java.util.ArrayList;
import java.util.List;

/**
 * The campus structure and the inventory, written once as plain data: the six buildings, their floors, the special places
 * and the kinds of items. {@link DemoDataLoader} uses it to fill the in-memory H2 database. On PostgreSQL the same data is
 * created by Flyway migrations V4 and V5: keep the two in step (the API tests check the numbers on both).
 *
 * Facts from the team: buildings A, B, C (canteen), D, E and L (library); the floors -1, 1, 2 and 3 in every building
 * except C, which has two floors; main auditoriums in E and C; cafeterias in B (floor -1), E (floor 1) and C (floor 1);
 * coffee shops in L and C; sofas, chairs, desks, plugs, windows, lights, switches, whiteboards, smartboards, printers,
 * CCTV and air conditioners in every building; microphones in some rooms (not placed yet).
 * Assumptions: C has the floors 1 and 2; the floors of the auditoriums and coffee shops are unknown (null).
 */
public final class CampusCatalog {
    private CampusCatalog() {}

    public record BuildingSpec(String name, String description, List<Integer> floors) {}

    /** floor is null when it is not known. */
    public record SpaceSpec(String building, Integer floor, String name, SpaceKind kind) {}

    /** inAreas: stands in the general area of every floor. inHalls: also in auditoriums, cafeterias and coffee shops. */
    public record ItemType(String name, String category, boolean safetyCritical, boolean inAreas, boolean inHalls) {
        public boolean standsIn(SpaceKind kind) {
            return kind == SpaceKind.AREA ? inAreas : inHalls;
        }
    }

    private static final List<Integer> FOUR_FLOORS = List.of(-1, 1, 2, 3);

    public static List<BuildingSpec> buildings() {
        return List.of(
                new BuildingSpec("Building A", null, FOUR_FLOORS),
                new BuildingSpec("Building B", null, FOUR_FLOORS),
                new BuildingSpec("Building C", "Canteen", List.of(1, 2)),
                new BuildingSpec("Building D", null, FOUR_FLOORS),
                new BuildingSpec("Building E", null, FOUR_FLOORS),
                new BuildingSpec("Building L", "Library", FOUR_FLOORS));
    }

    /** Every place: the general area of each floor first, then the special places. */
    public static List<SpaceSpec> spaces() {
        List<SpaceSpec> all = new ArrayList<>();
        for (BuildingSpec b : buildings()) {
            for (int floor : b.floors()) all.add(new SpaceSpec(b.name(), floor, "Floor " + floor, SpaceKind.AREA));
        }
        all.add(new SpaceSpec("Building E", null, "Main auditorium", SpaceKind.AUDITORIUM));
        all.add(new SpaceSpec("Building C", null, "Main auditorium", SpaceKind.AUDITORIUM));
        all.add(new SpaceSpec("Building B", -1, "Cafeteria", SpaceKind.CAFETERIA));
        all.add(new SpaceSpec("Building E", 1, "Cafeteria", SpaceKind.CAFETERIA));
        all.add(new SpaceSpec("Building C", 1, "Cafeteria", SpaceKind.CAFETERIA));
        all.add(new SpaceSpec("Building L", null, "Coffee shop", SpaceKind.COFFEE_SHOP));
        all.add(new SpaceSpec("Building C", null, "Coffee shop", SpaceKind.COFFEE_SHOP));
        return List.copyOf(all);
    }

    /** The kinds of items, in the order the app shows them. */
    public static List<ItemType> itemTypes() {
        return List.of(
                new ItemType("Sofa", "furniture", false, true, false),
                new ItemType("Chair", "furniture", false, true, true),
                new ItemType("Desk", "furniture", false, true, true),
                new ItemType("Plug socket", "electrical", false, true, true),
                new ItemType("Window", "structure", false, true, true),
                new ItemType("Light", "lighting", false, true, true),
                new ItemType("Switch", "electrical", false, true, true),
                new ItemType("Whiteboard", "equipment", false, true, false),
                new ItemType("Smartboard", "equipment", false, true, false),
                new ItemType("Printer", "equipment", false, true, false),
                new ItemType("CCTV", "security", true, true, true),
                new ItemType("Air conditioner", "climate", false, true, true),
                // only in some rooms, which are not known yet: not placed anywhere
                new ItemType("Microphone", "equipment", false, false, false));
    }

    /** How many items the catalog places in total (320 today). */
    public static int itemCount() {
        int total = 0;
        for (SpaceSpec s : spaces()) {
            for (ItemType t : itemTypes()) if (t.standsIn(s.kind())) total++;
        }
        return total;
    }
}
