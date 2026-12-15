package com.campuscare.dto;

import com.campuscare.domain.AppUser;
import com.campuscare.domain.Building;
import com.campuscare.domain.Role;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.Comparator;
import java.util.List;

public record UserDto(String id, String name, String email, String role, @JsonInclude(JsonInclude.Include.NON_NULL) List<String> buildings) {

    public static UserDto from(AppUser u) {
        List<String> buildings = u.getRole() == Role.STAFF
                ? u.getBuildings().stream().map(Building::getName).sorted(Comparator.naturalOrder()).toList()
                : null;
        return new UserDto(String.valueOf(u.getId()), u.getName(), u.getEmail(), u.getRole().name(), buildings);
    }
}
