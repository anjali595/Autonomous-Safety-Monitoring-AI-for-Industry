package com.industrialguard.service;

import com.industrialguard.dto.AlertResponse;
import com.industrialguard.entity.SafetyAlert;
import com.industrialguard.entity.SensorReading;
import com.industrialguard.entity.VisionEvent;
import com.industrialguard.exception.NotFoundException;
import com.industrialguard.model.AlertStatus;
import com.industrialguard.model.Severity;
import com.industrialguard.repository.SafetyAlertRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AlertService {
    private final SafetyAlertRepository alerts;
    private final JsonService json;

    public AlertService(SafetyAlertRepository alerts, JsonService json) {
        this.alerts = alerts;
        this.json = json;
    }

    @Transactional
    public void createSensorAlertIfNeeded(SensorReading reading) {
        Severity severity = SensorRules.severity(reading.getType(), reading.getValue());
        if (severity == Severity.safe) return;
        String title = switch (reading.getType()) {
            case temperature -> "Elevated temperature detected";
            case humidity -> "Humidity outside the normal range";
            case gas -> "Gas level exceeded safety threshold";
            case smoke -> "Smoke density exceeded safety threshold";
            case mq2 -> "MQ-2 raw signal outside supported range";
        };
        double threshold = switch (reading.getType()) {
            case temperature -> severity == Severity.critical ? 45 : 35;
            case humidity -> severity == Severity.critical ? 75 : 60;
            case gas -> severity == Severity.critical ? 80 : 50;
            case smoke -> severity == Severity.critical ? 30 : 15;
            case mq2 -> 4095;
        };
        String recommendation = severity == Severity.critical
                ? "Follow the site emergency procedure, verify the sensor reading, and isolate the affected zone if required."
                : "Monitor the reading and verify environmental controls in the affected zone.";
        alerts.save(new SafetyAlert(severity, title, reading.getType() + " sensor", "sensor", reading.getZone(),
                reading.getSiteId(), AlertStatus.active, recommendation,
                json.write(java.util.Map.of("type", reading.getType(), "value", reading.getValue(),
                        "unit", reading.getUnit(), "threshold", threshold)),
                reading.getRecordedAt()));
    }

    @Transactional
    public void createVisionAlertIfNeeded(VisionEvent event) {
        if (!event.isViolation()) return;
        Severity severity = event.getConfidence() >= 0.8 ? Severity.critical : Severity.warning;
        alerts.save(new SafetyAlert(severity,
                "PPE violation — " + event.getClassName(),
                "Camera " + event.getCameraId(), "vision", event.getZone(), event.getSiteId(),
                AlertStatus.active, "Verify PPE compliance in the affected area and follow site response procedures.",
                json.write(java.util.Map.of("eventType", event.getEventType(),
                        "className", event.getClassName(), "confidence", event.getConfidence(),
                        "evidenceRef", event.getEvidenceRef() == null ? "" : event.getEvidenceRef())),
                event.getOccurredAt()));
    }

    @Transactional(readOnly = true)
    public List<AlertResponse> list(Severity severity, AlertStatus status, String sourceType, String zone, String siteId) {
        return (siteId == null
                ? alerts.findAllByOrderByCreatedAtDesc()
                : alerts.findAllBySiteIdOrderByCreatedAtDesc(siteId)).stream()
                .filter(alert -> severity == null || alert.getSeverity() == severity)
                .filter(alert -> status == null || alert.getStatus() == status)
                .filter(alert -> sourceType == null || alert.getSourceType().equalsIgnoreCase(sourceType))
                .filter(alert -> zone == null || alert.getZone().toLowerCase().contains(zone.toLowerCase()))
                .map(this::response)
                .toList();
    }

    @Transactional(readOnly = true)
    public AlertResponse get(String id) {
        return response(require(id));
    }

    @Transactional
    public AlertResponse updateStatus(String id, AlertStatus status) {
        if (status == AlertStatus.active) throw new IllegalArgumentException("Alert status cannot be reset to active");
        SafetyAlert alert = require(id);
        alert.setStatus(status);
        return response(alerts.save(alert));
    }

    private SafetyAlert require(String id) {
        return alerts.findById(id).orElseThrow(() -> new NotFoundException("Alert not found: " + id));
    }

    private AlertResponse response(SafetyAlert alert) {
        return new AlertResponse(alert.getId(), alert.getSeverity(), alert.getTitle(), alert.getSource(),
                alert.getSourceType(), alert.getZone(), alert.getSiteId(), alert.getCreatedAt(), alert.getStatus(),
                alert.getSourceType().equals("sensor") ? json.read(alert.getContextJson()) : null,
                alert.getSourceType().equals("vision") ? json.read(alert.getContextJson()) : null,
                alert.getRecommendation());
    }
}
