package com.campuscare.service;

import com.campuscare.domain.InventoryItem;
import com.campuscare.dto.InventoryItemDto;
import com.campuscare.repository.InventoryItemRepository;
import com.campuscare.rules.PageSlice;
import com.campuscare.rules.Paging;
import com.campuscare.security.CurrentUser;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class InventoryService {

    private final InventoryItemRepository items;
    private final CurrentUser currentUser;

    public InventoryService(InventoryItemRepository items, CurrentUser currentUser) {
        this.items = items;
        this.currentUser = currentUser;
    }

    /** Optional filters: the building name and/or the id of a space (see GET /buildings). Both together must agree. */
    public PageSlice<InventoryItemDto> list(String building, String space, String page, String perPage) {
        currentUser.require();
        boolean byBuilding = building != null && !building.isBlank();
        boolean bySpace = space != null && !space.isBlank();
        List<InventoryItem> found;
        if (bySpace) {
            Long spaceId = Ids.parse(space);
            if (spaceId == null) throw ApiException.validation("space", "The value of space must be the id of a place.");
            found = items.findBySpace_IdOrderByIdAsc(spaceId);
            if (byBuilding) {
                String wanted = building.trim();
                found = found.stream().filter(i -> i.getBuilding().getName().equalsIgnoreCase(wanted)).toList();
            }
        } else if (byBuilding) {
            found = items.findByBuilding_NameIgnoreCaseOrderByIdAsc(building.trim());
        } else {
            found = items.findAllByOrderByIdAsc();
        }
        PageSlice<InventoryItem> slice = Paging.slice(found, Params.integer("page", page), Params.integer("perPage", perPage));
        return new PageSlice<>(slice.items().stream().map(InventoryItemDto::from).toList(), slice.total(), slice.page(), slice.perPage());
    }
}
