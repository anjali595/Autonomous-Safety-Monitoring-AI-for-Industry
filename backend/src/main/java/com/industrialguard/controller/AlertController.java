package com.industrialguard.controller;

import com.industrialguard.dto.AlertResponse;
import com.industrialguard.model.AlertStatus;
import com.industrialguard.model.Severity;
import com.industrialguard.service.AlertService;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/alerts")
public class AlertController {
    private final AlertService alerts;

    public AlertController(AlertService alerts) {
        this.alerts = alerts;
    }

    @GetMapping
    public List<AlertResponse> list(
            @RequestParam(name = "severity", required = false) Severity severity,
            @RequestParam(name = "status", required = false) AlertStatus status,
            @RequestParam(name = "source", required = false) String source,
            @RequestParam(name = "zone", required = false) String zone,
            @RequestParam(name = "siteId", required = false) String siteId) {
        return alerts.list(severity, status, source, zone, siteId);
    }

    @GetMapping("/{id}")
    public AlertResponse get(@PathVariable("id") String id) {
        return alerts.get(id);
    }

    @PatchMapping("/{id}/acknowledge")
    public AlertResponse acknowledge(@PathVariable("id") String id) {
        return alerts.updateStatus(id, AlertStatus.acknowledged);
    }

    @PatchMapping("/{id}/resolve")
    public AlertResponse resolve(@PathVariable("id") String id) {
        return alerts.updateStatus(id, AlertStatus.resolved);
    }
}
