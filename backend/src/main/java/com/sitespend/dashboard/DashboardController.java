package com.sitespend.dashboard;

import com.sitespend.auth.AuthUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DashboardController {

    private final DashboardService service;

    public DashboardController(DashboardService service) {
        this.service = service;
    }

    @GetMapping("/api/dashboard")
    public DashboardService.Dashboard dashboard(@AuthenticationPrincipal AuthUser caller) {
        return service.build(caller);
    }
}
