package com.campuscare.service;

import com.campuscare.domain.Space;
import com.campuscare.dto.BuildingDto;
import com.campuscare.repository.BuildingRepository;
import com.campuscare.repository.SpaceRepository;
import com.campuscare.security.CurrentUser;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class BuildingService {

    private final BuildingRepository buildings;
    private final SpaceRepository spaces;
    private final CurrentUser currentUser;

    public BuildingService(BuildingRepository buildings, SpaceRepository spaces, CurrentUser currentUser) {
        this.buildings = buildings;
        this.spaces = spaces;
        this.currentUser = currentUser;
    }

    /** Every building (by name) with its floors and places. */
    public List<BuildingDto> list() {
        currentUser.require();
        Map<Long, List<Space>> byBuilding = spaces.findAll().stream()
                .collect(Collectors.groupingBy(s -> s.getBuilding().getId()));
        return buildings.findAllByOrderByNameAsc().stream()
                .map(b -> BuildingDto.from(b, byBuilding.getOrDefault(b.getId(), List.of())))
                .toList();
    }
}
