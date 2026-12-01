package com.industrialguard.controller;

import com.industrialguard.dto.AnalyticsResponse;
import com.industrialguard.dto.DashboardResponse;
import com.industrialguard.service.AnalyticsService;
import com.industrialguard.service.DashboardService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class DashboardController {
    private final DashboardService dashboard;
    private final AnalyticsService analytics;

    public DashboardController(DashboardService dashboard, AnalyticsService analytics) {
        this.dashboard = dashboard;
        this.analytics = analytics;
    }

    @GetMapping("/dashboard")
    public DashboardResponse dashboard(@RequestParam(name = "siteId", required = false) String siteId) {
        return dashboard.overview(siteId);
    }

    @GetMapping("/analytics")
    public AnalyticsResponse analytics(@RequestParam(name = "siteId", required = false) String siteId) {
        return analytics.overview(siteId);
    }
}
