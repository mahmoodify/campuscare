package com.campuscare.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.campuscare.domain.SpaceKind;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** The campus facts the team gave, checked against the catalog (the same data as migration V4). */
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
    void everyBuildingHasTheFloorsMinusOneToThreeExceptCWhichHasTwo() {
        for (CampusCatalog.BuildingSpec b : CampusCatalog.buildings()) {
            if (b.name().equals("Building C")) assertEquals(List.of(1, 2), b.floors());
            else assertEquals(List.of(-1, 1, 2, 3), b.floors(), b.name());
        }
    }

    @Test
    void everyFloorHasExactlyOneGeneralArea() {
        for (CampusCatalog.BuildingSpec b : CampusCatalog.buildings()) {
            List<Integer> areaFloors = spacesOf(b.name()).stream().filter(s -> s.kind() == SpaceKind.AREA).map(CampusCatalog.SpaceSpec::floor).toList();
            assertEquals(b.floors(), areaFloors, b.name());
        }
    }

    @Test
    void auditoriumsCafeteriasAndCoffeeShopsAreInTheRightBuildings() {
        assertEquals(Set.of("Building E", "Building C"), buildingsWith(SpaceKind.AUDITORIUM));
        assertEquals(Set.of("Building B", "Building E", "Building C"), buildingsWith(SpaceKind.CAFETERIA));
        assertEquals(Set.of("Building L", "Building C"), buildingsWith(SpaceKind.COFFEE_SHOP));
    }

    private static Set<String> buildingsWith(SpaceKind kind) {
        return CampusCatalog.spaces().stream().filter(s -> s.kind() == kind).map(CampusCatalog.SpaceSpec::building).collect(Collectors.toSet());
    }

    @Test
    void cafeteriasAreOnTheFloorsTheTeamNamed() {
        assertEquals(-1, floorOf("Building B", SpaceKind.CAFETERIA));
        assertEquals(1, floorOf("Building E", SpaceKind.CAFETERIA));
        assertEquals(1, floorOf("Building C", SpaceKind.CAFETERIA));
    }

    private static Integer floorOf(String building, SpaceKind kind) {
        return spacesOf(building).stream().filter(s -> s.kind() == kind).findFirst().orElseThrow().floor();
    }

    @Test
    void placeNamesAreUniqueInsideABuildingAndFloorsAreOnlyMissingOnAuditoriumsAndCoffeeShops() {
        Set<String> seen = new HashSet<>();
        for (CampusCatalog.SpaceSpec s : CampusCatalog.spaces()) {
            assertTrue(seen.add(s.building() + "/" + s.name()), "duplicate " + s);
            if (s.floor() == null) assertTrue(s.kind() == SpaceKind.AUDITORIUM || s.kind() == SpaceKind.COFFEE_SHOP, s.toString());
        }
    }

    @Test
    void everyBuildingHasThePromisedItemsInTheGeneralAreaOfEveryFloor() {
        List<String> promised = List.of("Sofa", "Chair", "Desk", "Plug socket", "Window", "Light", "Switch", "Whiteboard", "Smartboard", "Printer", "CCTV", "Air conditioner");
        List<String> inAreas = CampusCatalog.itemTypes().stream().filter(t -> t.standsIn(SpaceKind.AREA)).map(CampusCatalog.ItemType::name).toList();
        assertEquals(promised, inAreas);
    }

    @Test
    void cctvIsTheOnlySafetyCriticalItem() {
        List<String> critical = CampusCatalog.itemTypes().stream().filter(CampusCatalog.ItemType::safetyCritical).map(CampusCatalog.ItemType::name).toList();
        assertEquals(List.of("CCTV"), critical);
    }

    @Test
    void microphonesExistAsAKindButAreNotPlacedYet() {
        assertTrue(CampusCatalog.itemTypes().stream().anyMatch(t -> t.name().equals("Microphone")));
        for (SpaceKind kind : SpaceKind.values()) {
            assertFalse(CampusCatalog.itemTypes().stream().filter(t -> t.name().equals("Microphone")).anyMatch(t -> t.standsIn(kind)), kind.name());
        }
    }

    @Test
    void hallsGetOnlyTheItemsThatMakeSenseInAHall() {
        List<String> inHalls = CampusCatalog.itemTypes().stream().filter(t -> t.standsIn(SpaceKind.CAFETERIA)).map(CampusCatalog.ItemType::name).toList();
        assertEquals(List.of("Chair", "Desk", "Plug socket", "Window", "Light", "Switch", "CCTV", "Air conditioner"), inHalls);
    }

    @Test
    void theTotalsMatchTheMigration() {
        assertEquals(29, CampusCatalog.spaces().size());
        assertEquals(22 * 12 + 7 * 8, CampusCatalog.itemCount());
        assertEquals(320, CampusCatalog.itemCount());
    }
}
