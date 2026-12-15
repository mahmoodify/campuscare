package com.campuscare.web;

import com.campuscare.dto.ApiResponse;
import com.campuscare.dto.Requests;
import com.campuscare.dto.SystemStatusDto;
import com.campuscare.service.ApiException;
import com.campuscare.service.SystemService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Demo switch for FR-11. Only exists when campuscare.demo.enabled=true. Administrators only (see SecurityConfig). */
@Tag(name = "Demo", description = "Only exists when DEMO_ENABLED=true. For showing the AI-outage fallback (FR-11).")
@RestController
@RequestMapping("/api/v1/system")
@ConditionalOnProperty(prefix = "campuscare.demo", name = "enabled", havingValue = "true")
public class DemoController {

    private final SystemService system;

    public DemoController(SystemService system) {
        this.system = system;
    }

    @Operation(summary = "Simulate an AI outage (demo)",
            description = "Administrators only, and only when `DEMO_ENABLED=true`. With `{\"down\": true}` new reports are saved with MEDIUM and `aiTriage: false` and the status shows `aiTriage: DOWN`. Send `{\"down\": false}` to switch back.")
    @PutMapping("/ai-simulation")
    public ApiResponse<SystemStatusDto> simulateOutage(@RequestBody Requests.AiSimulation request) {
        if (request == null || request.down() == null) {
            throw ApiException.validation("down", "Send {\"down\": true} or {\"down\": false}.");
        }
        return ApiResponse.ok(request.down() ? "AI triage is now simulated as DOWN." : "AI triage is back UP.",
                system.simulateAiOutage(request.down()));
    }
}
