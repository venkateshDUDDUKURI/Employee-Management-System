package com.portfolio.ems.dashboard;

import com.portfolio.ems.security.CurrentUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/dashboard")
public class DashboardController {
    private final DashboardService dashboard;

    public DashboardController(DashboardService dashboard) {
        this.dashboard = dashboard;
    }

    @GetMapping("/summary")
    DashboardService.Summary summary(@AuthenticationPrincipal CurrentUser user) {
        return dashboard.summary(user.role());
    }
}
