package com.campuscare.service;

import com.campuscare.domain.Role;
import com.campuscare.dto.SystemStatusDto;
import com.campuscare.security.CurrentUser;
import org.springframework.stereotype.Service;

@Service
public class SystemService {

    private final TriageService triage;
    private final AiSimulation simulation;
    private final CurrentUser currentUser;

    public SystemService(TriageService triage, AiSimulation simulation, CurrentUser currentUser) {
        this.triage = triage;
        this.simulation = simulation;
        this.currentUser = currentUser;
    }

    /** Shown on the administrator dashboard: a warning appears when AI triage is down (FR-11). */
    public SystemStatusDto status() {
        currentUser.requireAnyRole(Role.ADMIN);
        return new SystemStatusDto("UP", triage.isAvailable() ? "UP" : "DOWN");
    }

    /** Demo only: pretend that the AI service is down or back up. */
    public SystemStatusDto simulateAiOutage(boolean down) {
        currentUser.requireAnyRole(Role.ADMIN);
        simulation.setDown(down);
        return status();
    }
}
