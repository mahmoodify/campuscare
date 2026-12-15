package com.campuscare.service;

import com.campuscare.domain.Building;
import com.campuscare.domain.Report;
import com.campuscare.domain.Role;
import com.campuscare.dto.MetricsDto;
import com.campuscare.repository.BuildingRepository;
import com.campuscare.repository.ReportRepository;
import com.campuscare.rules.MetricsCalculator;
import com.campuscare.rules.ReportFact;
import com.campuscare.security.CurrentUser;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** FR-08: numbers for the administrator dashboard. */
@Service
@Transactional(readOnly = true)
public class MetricsService {

    private final ReportRepository reports;
    private final BuildingRepository buildings;
    private final CurrentUser currentUser;

    public MetricsService(ReportRepository reports, BuildingRepository buildings, CurrentUser currentUser) {
        this.reports = reports;
        this.buildings = buildings;
        this.currentUser = currentUser;
    }

    public MetricsDto maintenance() {
        currentUser.requireAnyRole(Role.ADMIN);
        Specification<Report> everything = (root, query, cb) -> cb.conjunction();
        List<ReportFact> facts = reports.findAll(everything).stream().map(Facts::of).toList();
        List<String> names = buildings.findAllByOrderByNameAsc().stream().map(Building::getName).toList();
        return MetricsDto.from(MetricsCalculator.compute(facts, names));
    }
}
