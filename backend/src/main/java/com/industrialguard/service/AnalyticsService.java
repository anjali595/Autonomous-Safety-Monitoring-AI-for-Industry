package com.industrialguard.service;

import com.industrialguard.dto.AnalyticsResponse;
import com.industrialguard.dto.SensorStatusResponse;
import com.industrialguard.entity.SensorReading;
import com.industrialguard.entity.SafetyIncident;
import com.industrialguard.model.Severity;
import com.industrialguard.repository.SensorReadingRepository;
import com.industrialguard.repository.SafetyAlertRepository;
import com.industrialguard.repository.SafetyIncidentRepository;
import com.industrialguard.repository.VisionEventRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnalyticsService {
    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH);
    private final SensorReadingRepository readings;
    private final VisionEventRepository visionEvents;
    private final SafetyAlertRepository alerts;
    private final SafetyIncidentRepository incidents;
    private final RiskService riskService;

    public AnalyticsService(SensorReadingRepository readings, VisionEventRepository visionEvents,
            SafetyAlertRepository alerts, SafetyIncidentRepository incidents, RiskService riskService) {
        this.readings = readings;
        this.visionEvents = visionEvents;
        this.alerts = alerts;
        this.incidents = incidents;
        this.riskService = riskService;
    }

    @Transactional(readOnly = true)
    public AnalyticsResponse overview() {
        return overview(null);
    }

    @Transactional(readOnly = true)
    public AnalyticsResponse overview(String siteId) {
        Instant now = Instant.now();
        Instant sixMonthsAgo = now.minus(Duration.ofDays(183));
        Instant thirtyDaysAgo = now.minus(Duration.ofDays(30));
        List<SensorReading> sensorHistory = siteId == null
                ? readings.findByRecordedAtBetweenOrderByRecordedAtAsc(sixMonthsAgo, now)
                : readings.findBySiteIdAndRecordedAtBetweenOrderByRecordedAtAsc(siteId, sixMonthsAgo, now);
        List<SafetyIncident> allIncidents = siteId == null
                ? incidents.findAllByOrderByCreatedAtDesc()
                : incidents.findAllBySiteIdOrderByCreatedAtDesc(siteId);
        var allAlerts = siteId == null
                ? alerts.findAllByOrderByCreatedAtDesc()
                : alerts.findAllBySiteIdOrderByCreatedAtDesc(siteId);
        var visionHistory = siteId == null
                ? visionEvents.findTop100ByOrderByOccurredAtDesc()
                : visionEvents.findTop100BySiteIdOrderByOccurredAtDesc(siteId);

        Map<String, Long> alertsBySeverity = allAlerts.stream().collect(Collectors.groupingBy(
                item -> capitalize(item.getSeverity().name()), TreeMap::new, Collectors.counting()));
        List<AnalyticsResponse.CountPoint> alertPoints = countPoints(alertsBySeverity);

        Map<String, Long> incidentCategories = allIncidents.stream().collect(Collectors.groupingBy(
                SafetyIncident::getType, TreeMap::new, Collectors.counting()));
        List<AnalyticsResponse.CountPoint> incidentPoints = countPoints(incidentCategories);

        Map<YearMonth, long[]> monthly = new TreeMap<>();
        for (int i = 5; i >= 0; i--) monthly.put(YearMonth.from(now.atZone(ZoneOffset.UTC).minusMonths(i)), new long[4]);
        for (SensorReading reading : sensorHistory) {
            long[] totals = monthly.get(YearMonth.from(reading.getRecordedAt().atZone(ZoneOffset.UTC)));
            if (totals != null && SensorRules.severity(reading.getType(), reading.getValue()) != Severity.safe) {
                int index = switch (reading.getType()) {
                    case gas -> 0;
                    case temperature -> 2;
                    case smoke -> 3;
                    case humidity -> -1;
                    case mq2 -> -1;
                };
                if (index >= 0) totals[index] += 1;
            }
        }
        Map<YearMonth, Long> monthlyPpe = visionHistory.stream()
                .filter(event -> event.isViolation() && !event.getOccurredAt().isBefore(sixMonthsAgo))
                .collect(Collectors.groupingBy(event -> YearMonth.from(event.getOccurredAt().atZone(ZoneOffset.UTC)),
                        Collectors.counting()));
        List<AnalyticsResponse.HazardMonth> hazardMonths = monthly.entrySet().stream()
                .map(entry -> new AnalyticsResponse.HazardMonth(entry.getKey().format(MONTH_FORMAT),
                        entry.getValue()[0], monthlyPpe.getOrDefault(entry.getKey(), 0L),
                        entry.getValue()[2], entry.getValue()[3]))
                .toList();

        Map<String, Long> zoneScore = new HashMap<>();
        for (SensorReading reading : sensorHistory) {
            Severity severity = SensorRules.severity(reading.getType(), reading.getValue());
            if (severity != Severity.safe) zoneScore.merge(reading.getZone(), severity == Severity.critical ? 3L : 2L, Long::sum);
        }
        visionHistory.stream().filter(event -> event.isViolation())
                .forEach(event -> zoneScore.merge(event.getZone(), 2L, Long::sum));
        List<AnalyticsResponse.ZoneRisk> hotspots = zoneScore.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .map(entry -> new AnalyticsResponse.ZoneRisk(entry.getKey(), entry.getValue())).toList();

        Map<String, Long> resolutionCounts = allIncidents.stream().collect(Collectors.groupingBy(
                incident -> capitalize(incident.getStatus().name()), TreeMap::new, Collectors.counting()));
        List<AnalyticsResponse.CountPoint> resolutionPoints = countPoints(resolutionCounts);
        List<SensorStatusResponse.HistoryPoint> risks = riskService.history(thirtyDaysAgo, siteId).stream()
                .map(risk -> new SensorStatusResponse.HistoryPoint(
                        risk.timestamp().toString(), risk.score(), risk.timestamp())).toList();
        List<SafetyIncident> resolved = allIncidents.stream()
                .filter(item -> item.getStatus().name().equals("resolved")).toList();
        String averageResolution = resolved.isEmpty() ? null : String.format(Locale.ROOT, "%.1f hours",
                resolved.stream().mapToLong(item -> Duration.between(item.getCreatedAt(), item.getUpdatedAt()).toMinutes())
                        .average().orElse(0) / 60.0);
        Double avgRisk = riskService.history(thirtyDaysAgo, siteId).stream().mapToInt(item -> item.score()).average().stream()
                .boxed().findFirst().orElse(null);
        String frequentHazard = incidentCategories.entrySet().stream().max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey).orElse(null);
        String highestZone = hotspots.isEmpty() ? null : hotspots.get(0).zone();
        long criticalIncidents = allIncidents.stream()
                .filter(item -> item.getSeverity() == Severity.critical && item.getCreatedAt().isAfter(thirtyDaysAgo))
                .count();
        return new AnalyticsResponse(risks, alertPoints, incidentPoints, hazardMonths, resolutionPoints, hotspots,
                new AnalyticsResponse.Kpis(avgRisk, criticalIncidents, frequentHazard, highestZone, averageResolution));
    }

    private List<AnalyticsResponse.CountPoint> countPoints(Map<String, Long> counts) {
        return counts.entrySet().stream().map(entry -> new AnalyticsResponse.CountPoint(entry.getKey(), entry.getValue())).toList();
    }

    private String capitalize(String value) {
        return value.isEmpty() ? value : value.substring(0, 1).toUpperCase(Locale.ROOT) + value.substring(1);
    }
}
