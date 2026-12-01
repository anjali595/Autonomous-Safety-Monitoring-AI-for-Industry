package com.industrialguard.dto;

import java.util.List;

public record AnalyticsResponse(
        List<SensorStatusResponse.HistoryPoint> riskOverTime,
        List<CountPoint> alertsBySeverity,
        List<CountPoint> incidentsByCategory,
        List<HazardMonth> hazardFrequency,
        List<CountPoint> resolutionStatus,
        List<ZoneRisk> zoneHotspots,
        Kpis kpis) {
    public record CountPoint(String name, long value) {}
    public record HazardMonth(String month, long gas, long ppe, long temperature, long smoke) {}
    public record ZoneRisk(String zone, long risk) {}
    public record Kpis(Double avgRiskScore, long criticalIncidents, String mostFrequentHazard,
                       String highestRiskZone, String avgResolutionTime) {}
}
