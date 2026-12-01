package com.industrialguard.dto;

import java.util.List;
import java.util.Map;

public record DashboardResponse(
        RiskResponse risk,
        Map<String, SensorStatusResponse> sensors,
        List<AlertResponse> alerts,
        List<IncidentResponse> incidents,
        Metrics metrics) {
    public record Metrics(int onlineSensors, int totalSensors, long activeAlerts, long openIncidents,
                          long criticalAlertsToday, long visionEventsToday) {}
}
