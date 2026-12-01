package com.industrialguard.service;

import com.industrialguard.dto.*;
import com.industrialguard.model.AlertStatus;
import com.industrialguard.model.IncidentStatus;
import com.industrialguard.model.Severity;
import com.industrialguard.model.SensorType;
import com.industrialguard.repository.SafetyAlertRepository;
import com.industrialguard.repository.SafetyIncidentRepository;
import com.industrialguard.repository.VisionEventRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {
    private final RiskService riskService;
    private final SensorService sensorService;
    private final AlertService alertService;
    private final IncidentService incidentService;
    private final SafetyAlertRepository alerts;
    private final SafetyIncidentRepository incidents;
    private final VisionEventRepository visionEvents;

    public DashboardService(RiskService riskService, SensorService sensorService, AlertService alertService,
            IncidentService incidentService, SafetyAlertRepository alerts, SafetyIncidentRepository incidents,
            VisionEventRepository visionEvents) {
        this.riskService = riskService;
        this.sensorService = sensorService;
        this.alertService = alertService;
        this.incidentService = incidentService;
        this.alerts = alerts;
        this.incidents = incidents;
        this.visionEvents = visionEvents;
    }

    @Transactional(readOnly = true)
    public DashboardResponse overview() {
        return overview(null);
    }

    @Transactional(readOnly = true)
    public DashboardResponse overview(String siteId) {
        Instant today = LocalDate.now(ZoneOffset.UTC).atStartOfDay().toInstant(ZoneOffset.UTC);
        Map<String, SensorStatusResponse> sensors = sensorService.latest(siteId);
        long online = sensors.values().stream().filter(SensorStatusResponse::online).count();
        List<AlertResponse> alertList = alertService.list(null, null, null, null, siteId);
        List<IncidentResponse> incidentList = incidentService.list(null, null, siteId);
        long activeAlerts = alertList.stream().filter(alert ->
                alert.status() == AlertStatus.active || alert.status() == AlertStatus.acknowledged).count();
        long openIncidents = incidentList.stream()
                .filter(incident -> incident.status() != IncidentStatus.resolved).count();
        long criticalToday = alertList.stream()
                .filter(alert -> alert.severity() == Severity.critical && !alert.timestamp().isBefore(today))
                .count();
        long visionToday = siteId == null
                ? visionEvents.countByOccurredAtAfter(today)
                : visionEvents.countBySiteIdAndOccurredAtAfter(siteId, today);
        return new DashboardResponse(riskService.currentOrNull(siteId), sensors,
                alertList.stream().filter(alert -> alert.status() != AlertStatus.resolved).limit(5).toList(),
                incidentList.stream().limit(5).toList(),
                new DashboardResponse.Metrics((int) online, SensorType.values().length,
                        activeAlerts, openIncidents, criticalToday, visionToday));
    }
}
