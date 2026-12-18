package com.campuscare.dto;

import com.campuscare.domain.InventoryItem;
import com.campuscare.domain.Space;

/**
 * An item that can be reported. "location" is the readable place ("Level 2", "A203 - Print & Copy Room (Level 2)");
 * spaceId, floor, space and spaceType describe the same place in parts.
 */
public record InventoryItemDto(
        String id,
        String name,
        String category,
        String building,
        String location,
        boolean safetyCritical,
        boolean canBeMissing,
        String spaceId,
        Integer floor,
        String space,
        String spaceType) {

    public static InventoryItemDto from(InventoryItem i) {
        Space s = i.getSpace();
        return new InventoryItemDto(String.valueOf(i.getId()), i.getName(), i.getCategory(), i.getBuilding().getName(),
                i.getLocation(), i.isSafetyCritical(), i.isCanBeMissing(), String.valueOf(s.getId()), s.getFloor(), s.getName(), s.getKind().name());
    }
}
