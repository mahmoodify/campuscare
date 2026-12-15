package com.campuscare.dto;

import com.campuscare.domain.Space;
import com.campuscare.domain.SpaceKind;
import java.util.Comparator;

/**
 * A place in a building. "floor" is null when the floor is not known. "type" is AREA (the general area of a floor),
 * ROOM, AUDITORIUM, CAFETERIA or COFFEE_SHOP. "label" is the name with its floor, for example "Cafeteria (floor -1)".
 */
public record SpaceDto(String id, String name, Integer floor, String type, String label) {

    /** By floor (places without a floor last), then the general area first, then by name. */
    public static final Comparator<SpaceDto> DISPLAY_ORDER = Comparator
            .comparing(SpaceDto::floor, Comparator.nullsLast(Comparator.<Integer>naturalOrder()))
            .thenComparing(s -> !SpaceKind.AREA.name().equals(s.type()))
            .thenComparing(SpaceDto::name);

    public static SpaceDto from(Space s) {
        return new SpaceDto(String.valueOf(s.getId()), s.getName(), s.getFloor(), s.getKind().name(), s.getLabel());
    }
}
