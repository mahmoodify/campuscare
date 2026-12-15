package com.campuscare.repository;

import com.campuscare.domain.InventoryItem;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryItemRepository extends JpaRepository<InventoryItem, Long> {

    List<InventoryItem> findAllByOrderByIdAsc();

    List<InventoryItem> findByBuilding_NameIgnoreCaseOrderByIdAsc(String buildingName);

    List<InventoryItem> findBySpace_IdOrderByIdAsc(Long spaceId);

    /** One item by where it is: building name, name of the space ("Floor 2") and name of the item ("Light"). */
    Optional<InventoryItem> findByBuilding_NameAndSpace_NameAndName(String building, String space, String name);
}
