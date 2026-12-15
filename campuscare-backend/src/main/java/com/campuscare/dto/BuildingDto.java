package com.campuscare.dto;

import com.campuscare.domain.Building;
import com.campuscare.domain.Space;
import java.util.List;
import java.util.Objects;

/** A building with its floors and its places, so that the app can offer "building, floor, place" without scanning the inventory. */
public record BuildingDto(String id, String name, String description, List<Integer> floors, List<SpaceDto> spaces) {

    public static BuildingDto from(Building b, List<Space> places) {
        List<SpaceDto> spaces = places.stream().map(SpaceDto::from).sorted(SpaceDto.DISPLAY_ORDER).toList();
        List<Integer> floors = spaces.stream().map(SpaceDto::floor).filter(Objects::nonNull).distinct().sorted().toList();
        return new BuildingDto(String.valueOf(b.getId()), b.getName(), b.getDescription(), floors, spaces);
    }
}
