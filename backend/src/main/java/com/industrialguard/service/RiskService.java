package com.industrialguard.service;

import com.industrialguard.dto.RiskResponse;
import com.industrialguard.dto.SensorStatusResponse;
import com.industrialguard.entity.RiskAssessment;
import com.industrialguard.entity.SensorReading;
import com.industrialguard.entity.SensorModelPrediction;
import com.industrialguard.entity.VisionEvent;
import com.industrialguard.exception.NotFoundException;
import com.industrialguard.model.RiskLevel;
import com.industrialguard.model.SensorType;
import com.industrialguard.model.Severity;
import com.industrialguard.repository.RiskAssessmentRepository;
import com.industrialguard.repository.SensorReadingRepository;
import com.industrialguard.repository.SensorModelPredictionRepository;
import com.industrialguard.repository.VisionEventRepository;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RiskService {
    private static final DateTimeFormatter LABEL_FORMAT = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneOffset.UTC);
    private final SensorReadingRepository readings;
    private final VisionEventRepository visionEvents;
    private final RiskAssessmentRepository assessments;
    private final SensorModelPredictionRepository modelPredictions;
    private final JsonService json;
    private final AlertService alertService;

    public RiskService(SensorReadingRepository readings, VisionEventRepository visionEvents,
                       RiskAssessmentRepository assessments, SensorModelPredictionRepository modelPredictions,
                       JsonService json, AlertService alertService) {
        this.readings = readings;
        this.visionEvents = visionEvents;
        this.assessments = assessments;
        this.modelPredictions = modelPredictions;
        this.json = json;
        this.alertService = alertService;
    }

    @Transactional
    public RiskResponse recalculate() {
        return recalculate(null);
    }

    @Transactional
    public RiskResponse recalculate(String siteId) {
        Instant now = Instant.now();
        RiskLevel previousState = (siteId == null
                ? assessments.findFirstByOrderByAssessedAtDesc()
                : assessments.findFirstBySiteIdOrderByAssessedAtDesc(siteId))
                .map(RiskAssessment::getState).orElse(null);
        int critical = 0;
        int warning = 0;
        int positiveModelPredictions = 0;
        List<RiskResponse.Contribution> contributions = new ArrayList<>();
        for (SensorType type : SensorType.values()) {
            List<SensorReading> latest = siteId == null
                    ? readings.findTop72ByTypeOrderByRecordedAtDesc(type)
                    : readings.findTop72BySiteIdAndTypeOrderByRecordedAtDesc(siteId, type);
            if (latest.isEmpty()) continue;
            SensorReading reading = latest.get(0);
            Severity severity = SensorRules.severity(type, reading.getValue());
            if (severity == Severity.critical) critical++;
            if (severity == Severity.warning) warning++;
            contributions.add(new RiskResponse.Contribution(
                    type.name() + " " + severity.name().toLowerCase() + " (" + reading.getValue() + " " + reading.getUnit() + ")",
                    severity == Severity.critical ? "high" : severity == Severity.warning ? "medium" : "low"));
        }

        List<VisionEvent> siteEvents = siteId == null
                ? visionEvents.findTop100ByOrderByOccurredAtDesc()
                : visionEvents.findTop100BySiteIdOrderByOccurredAtDesc(siteId);
        List<VisionEvent> recentViolations = siteEvents.stream()
                .filter(VisionEvent::isViolation)
                .filter(event -> event.getOccurredAt().isAfter(now.minusSeconds(900)))
                .toList();
        List<SensorModelPrediction> recentPredictions = siteId == null
                ? modelPredictions.findTop100ByPredictedAtAfterOrderByPredictedAtDesc(now.minusSeconds(900))
                : modelPredictions.findTop100BySiteIdOrderByPredictedAtDesc(siteId).stream()
                        .filter(prediction -> prediction.getPredictedAt().isAfter(now.minusSeconds(900)))
                        .toList();
        positiveModelPredictions = (int) recentPredictions.stream()
                .filter(prediction -> "1".equals(prediction.getPrediction()))
                .count();
        if (positiveModelPredictions > 0) {
            contributions.add(new RiskResponse.Contribution(
                    positiveModelPredictions + " positive fire-alarm model prediction(s) in the last 15 minutes",
                    "high"));
        }
        int highConfidenceViolations = (int) recentViolations.stream().filter(event -> event.getConfidence() >= 0.8).count();
        int lowConfidenceViolations = recentViolations.size() - highConfidenceViolations;
        if (!recentViolations.isEmpty()) {
            contributions.add(new RiskResponse.Contribution(
                    recentViolations.size() + " PPE violation event(s) in the last 15 minutes",
                    highConfidenceViolations > 0 ? "high" : "medium"));
        }
        if (contributions.isEmpty()) {
            contributions.add(new RiskResponse.Contribution("No sensor or vision observations are available", "low"));
        }

        RiskLevel state;
        int score;
        if (critical > 0 || highConfidenceViolations > 0 || positiveModelPredictions > 0) {
            state = RiskLevel.CRITICAL;
            score = Math.min(100, 65 + Math.max(0, critical - 1) * 10
                    + highConfidenceViolations * 5 + positiveModelPredictions * 5);
        } else if (warning > 0 || lowConfidenceViolations > 0) {
            state = RiskLevel.WARNING;
            score = Math.min(64, 30 + Math.max(0, warning - 1) * 5 + lowConfidenceViolations * 5);
        } else {
            state = RiskLevel.SAFE;
            score = 0;
        }
        String explanation = "Rule-based assessment from persisted sensor readings and PPE events from the last 15 minutes. "
                + "Only received observations are evaluated; missing sources are not assumed safe.";
        RiskAssessment saved = assessments.save(new RiskAssessment(
                score, state, explanation, json.write(contributions), now, siteId));
        if (state == RiskLevel.CRITICAL && previousState != RiskLevel.CRITICAL) {
            alertService.createCriticalRiskAlertIfNeeded(siteId, score, json.write(contributions), now);
        }
        return response(saved, true);
    }

    @Transactional(readOnly = true)
    public RiskResponse current() {
        return current(null);
    }

    @Transactional(readOnly = true)
    public RiskResponse current(String siteId) {
        return (siteId == null
                ? assessments.findFirstByOrderByAssessedAtDesc()
                : assessments.findFirstBySiteIdOrderByAssessedAtDesc(siteId))
                .map(item -> response(item, true))
                .orElseThrow(() -> new NotFoundException("No risk assessment exists until sensor or vision data is received"));
    }

    @Transactional(readOnly = true)
    public RiskResponse currentOrNull() {
        return currentOrNull(null);
    }

    @Transactional(readOnly = true)
    public RiskResponse currentOrNull(String siteId) {
        return (siteId == null
                ? assessments.findFirstByOrderByAssessedAtDesc()
                : assessments.findFirstBySiteIdOrderByAssessedAtDesc(siteId))
                .map(item -> response(item, true)).orElse(null);
    }

    @Transactional(readOnly = true)
    public List<RiskResponse> history(Instant since) {
        return history(since, null);
    }

    @Transactional(readOnly = true)
    public List<RiskResponse> history(Instant since, String siteId) {
        return (siteId == null
                ? assessments.findByAssessedAtAfterOrderByAssessedAtAsc(since)
                : assessments.findBySiteIdAndAssessedAtAfterOrderByAssessedAtAsc(siteId, since)).stream()
                .map(item -> response(item, false)).toList();
    }

    private RiskResponse response(RiskAssessment assessment, boolean includeHistory) {
        List<RiskResponse.Contribution> contributions = new ArrayList<>();
        json.read(assessment.getContributingJson()).forEach(node ->
                contributions.add(new RiskResponse.Contribution(node.path("signal").asText(), node.path("weight").asText())));
        List<SensorStatusResponse.HistoryPoint> history = includeHistory
                ? (assessment.getSiteId() == null
                        ? assessments.findByAssessedAtAfterOrderByAssessedAtAsc(Instant.now().minusSeconds(86_400))
                        : assessments.findBySiteIdAndAssessedAtAfterOrderByAssessedAtAsc(
                                assessment.getSiteId(), Instant.now().minusSeconds(86_400))).stream()
                        .map(item -> new SensorStatusResponse.HistoryPoint(
                                LABEL_FORMAT.format(item.getAssessedAt()), item.getScore(), item.getAssessedAt()))
                        .toList()
                : List.of();
        return new RiskResponse(assessment.getScore(), assessment.getState(), assessment.getAssessedAt(),
                assessment.getExplanation(), contributions, history);
    }
}
