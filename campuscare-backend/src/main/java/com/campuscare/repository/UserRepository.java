package com.campuscare.repository;

import com.campuscare.domain.AppUser;
import com.campuscare.domain.Building;
import com.campuscare.domain.Role;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByEmailIgnoreCase(String email);

    List<AppUser> findByRole(Role role);

    /** FR-03: the staff members responsible for a building, oldest account first. */
    @Query("select u from AppUser u where u.role = :role and :building member of u.buildings order by u.id")
    List<AppUser> findStaffResponsibleFor(@Param("role") Role role, @Param("building") Building building);
}
