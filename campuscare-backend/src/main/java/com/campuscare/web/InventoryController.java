package com.campuscare.web;

import com.campuscare.dto.ApiResponse;
import com.campuscare.dto.InventoryItemDto;
import com.campuscare.service.InventoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Inventory", description = "The preset items (equipment) that students report problems about.")
@RestController
@RequestMapping("/api/v1/inventory-items")
public class InventoryController {

    private final InventoryService inventory;

    public InventoryController(InventoryService inventory) {
        this.inventory = inventory;
    }

    @Operation(summary = "List inventory items",
            description = "The preset items students choose from on the report screens. Optional filters: `building` (the building name, any capitals) and `space` "
                    + "(the id of a place from the buildings list). Paged: default 10 per page, at most 100.")
    @GetMapping
    public ApiResponse<List<InventoryItemDto>> list(
            @Parameter(description = "Building name, for example \"Building A\".") @RequestParam(required = false) String building,
            @Parameter(description = "Id of a place from `GET /buildings`, for example the id of \"Floor 2\" in Building A.") @RequestParam(required = false) String space,
            @Parameter(description = "Page number, starting at 1.") @RequestParam(required = false) String page,
            @Parameter(description = "Items per page (default 10, at most 100).") @RequestParam(required = false) String perPage) {
        return ApiResponse.page("Inventory items retrieved successfully.", inventory.list(building, space, page, perPage));
    }
}
