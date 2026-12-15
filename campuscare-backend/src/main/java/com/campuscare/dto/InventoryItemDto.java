package com.campuscare.dto;

import com.campuscare.domain.InventoryItem;
import com.campuscare.domain.Space;

/**
 * An item that can be reported. "location" is the readable place ("Floor 2", "Cafeteria (floor -1)"); spaceId, floor,
 * space and spaceType describe the same place in parts. "floor" is null when the floor is not known.
 */
public record InventoryItemDto(
        String id,
        String name,
        String category,
        String building,
        String location,
        boolean safetyCritical,
        String spaceId,
        Integer floor,
        String space,
        String spaceType) {

    public static InventoryItemDto from(InventoryItem i) {
        Space s = i.getSpace();
        return new InventoryItemDto(String.valueOf(i.getId()), i.getName(), i.getCategory(), i.getBuilding().getName(),
                i.getLocation(), i.isSafetyCritical(), String.valueOf(s.getId()), s.getFloor(), s.getName(), s.getKind().name());
    }
}
