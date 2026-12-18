package com.campuscare.config;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import com.campuscare.domain.SpaceKind;

/** Checks the campus rooms, levels, room-appropriate inventory, Window/Glass naming, and canBeMissing rules. */
class CampusCatalogTest {

    private static List<CampusCatalog.SpaceSpec> spacesOf(String building) {
        return CampusCatalog.spaces().stream().filter(s -> s.building().equals(building)).toList();
    }

    @Test
    void thereAreSixBuildingsAndTwoOfThemHaveAPurpose() {
        List<String> names = CampusCatalog.buildings().stream().map(CampusCatalog.BuildingSpec::name).toList();
        assertEquals(List.of("Building A", "Building B", "Building C", "Building D", "Building E", "Building L"), names);
        assertEquals("Canteen", CampusCatalog.buildings().get(2).description());
        assertEquals("Library", CampusCatalog.buildings().get(5).description());
    }

    @Test
    void everyBuildingHasItsAssignedLevelsAndCommonAreas() {
        assertEquals(List.of(1, 2, 3, 4), CampusCatalog.buildings().get(0).floors());
        assertEquals(List.of(0, 1, 2, 3), CampusCatalog.buildings().get(1).floors());
        assertEquals(List.of(1, 2), CampusCatalog.buildings().get(2).floors());
        assertEquals(List.of(0, 1, 2, 3, 4), CampusCatalog.buildings().get(3).floors());
        assertEquals(List.of(0, 1, 2, 3, 4), CampusCatalog.buildings().get(4).floors());
        assertEquals(List.of(0, 1, 2, 3), CampusCatalog.buildings().get(5).floors());

        for (CampusCatalog.BuildingSpec b : CampusCatalog.buildings()) {
            List<CampusCatalog.SpaceSpec> areas = spacesOf(b.name()).stream().filter(s -> s.kind() == SpaceKind.AREA).toList();
            assertEquals(b.floors(), areas.stream().map(CampusCatalog.SpaceSpec::floor).toList(), b.name());
            for (CampusCatalog.SpaceSpec a : areas) {
                assertEquals("Level " + a.floor(), a.name());
            }
        }
    }

    @Test
    void auditoriumsCafeteriasAndCoffeeShopsAreInTheRightBuildings() {
        assertEquals(Set.of("Building E", "Building C"), buildingsWith(SpaceKind.AUDITORIUM));
        assertEquals(Set.of("Building B", "Building C"), buildingsWith(SpaceKind.CAFETERIA));
        assertEquals(Set.of("Building E", "Building L", "Building C"), buildingsWith(SpaceKind.COFFEE_SHOP));
    }

    private static Set<String> buildingsWith(SpaceKind kind) {
        return CampusCatalog.spaces().stream().filter(s -> s.kind() == kind).map(CampusCatalog.SpaceSpec::building).collect(Collectors.toSet());
    }

    @Test
    void placeNamesAreUniqueInsideABuildingAndEverySpaceHasALevel() {
        Set<String> seen = new HashSet<>();
        for (CampusCatalog.SpaceSpec s : CampusCatalog.spaces()) {
            assertTrue(seen.add(s.building() + "/" + s.name()), "duplicate " + s);
            assertTrue(s.floor() != null, "missing level on " + s);
        }
    }

    @Test
    void windowIsNamedWindowGlassAndCctvIsSafetyCritical() {
        List<String> names = CampusCatalog.itemTypes().stream().map(CampusCatalog.ItemType::name).toList();
        assertTrue(names.contains("Window/Glass"));
        assertFalse(names.contains("Window"));
        List<String> critical = CampusCatalog.itemTypes().stream().filter(CampusCatalog.ItemType::safetyCritical).map(CampusCatalog.ItemType::name).toList();
        assertEquals(List.of("CCTV"), critical);
    }

    @Test
    void printRoomsDoNotHaveWhiteboardSmartboardOrSofa() {
        List<String> inPrintRoom = CampusCatalog.itemTypes().stream()
                .filter(t -> t.standsIn(CampusCatalog.RoomProfile.PRINT_ROOM))
                .map(CampusCatalog.ItemType::name)
                .toList();
        assertTrue(inPrintRoom.contains("Printer"));
        assertFalse(inPrintRoom.contains("Whiteboard"));
        assertFalse(inPrintRoom.contains("Smartboard"));
        assertFalse(inPrintRoom.contains("Sofa"));
    }

    @Test
    void fixedFixturesCannotBeReportedMissingWhileMovableItemsCan() {
        Set<String> canMiss = CampusCatalog.itemTypes().stream()
                .filter(CampusCatalog.ItemType::canBeMissing)
                .map(CampusCatalog.ItemType::name)
                .collect(Collectors.toSet());
        assertTrue(canMiss.contains("Chair"));
        assertTrue(canMiss.contains("Desk"));
        assertTrue(canMiss.contains("Sofa"));
        assertTrue(canMiss.contains("CCTV"));
        assertTrue(canMiss.contains("Computer"));
        assertTrue(canMiss.contains("Microphone"));

        assertFalse(canMiss.contains("Air conditioner"));
        assertFalse(canMiss.contains("Window/Glass"));
        assertFalse(canMiss.contains("Light"));
        assertFalse(canMiss.contains("Plug socket"));
        assertFalse(canMiss.contains("Switch"));
        assertFalse(canMiss.contains("Whiteboard"));
        assertFalse(canMiss.contains("Smartboard"));
        assertFalse(canMiss.contains("Printer"));
    }

    @Test
    void microphonesArePlacedInAuditoriumsConferenceAndCreativeRooms() {
        CampusCatalog.ItemType mic = CampusCatalog.itemTypes().stream()
                .filter(t -> t.name().equals("Microphone")).findFirst().orElseThrow();
        assertTrue(mic.standsIn(CampusCatalog.RoomProfile.AUDITORIUM));
        assertTrue(mic.standsIn(CampusCatalog.RoomProfile.CONFERENCE));
        assertTrue(mic.standsIn(CampusCatalog.RoomProfile.CREATIVE));
        assertFalse(mic.standsIn(CampusCatalog.RoomProfile.PRINT_ROOM));
    }

    @Test
    void theTotalsMatchTheCatalog() {
        assertEquals(368, CampusCatalog.spaces().size());
        assertEquals(3118, CampusCatalog.itemCount());
    }
}
