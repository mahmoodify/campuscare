package com.campuscare.web;

import com.campuscare.dto.ApiResponse;
import com.campuscare.dto.BuildingDto;
import com.campuscare.service.BuildingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Buildings", description = "The campus buildings with their floors and places (floor areas, auditoriums, cafeterias, coffee shops, rooms).")
@RestController
@RequestMapping("/api/v1/buildings")
public class BuildingController {

    private final BuildingService buildings;

    public BuildingController(BuildingService buildings) {
        this.buildings = buildings;
    }

    @Operation(summary = "List buildings",
            description = "Every building with its floors and its places, in the order the report screens show them. "
                    + "A place has a `type` (AREA = the general area of a floor, ROOM, AUDITORIUM, CAFETERIA, COFFEE_SHOP) and a `floor` "
                    + "that is null when the floor is not known. Use a place's `id` as the `space` filter of the inventory list.")
    @GetMapping
    public ApiResponse<List<BuildingDto>> list() {
        return ApiResponse.ok("Buildings retrieved successfully.", buildings.list());
    }
}
