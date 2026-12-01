package com.industrialguard.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "vision_events", indexes = @Index(name = "idx_vision_time", columnList = "occurred_at"))
public class VisionEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    @Column(name = "event_type", nullable = false)
    private String eventType;
    @Column(name = "class_name", nullable = false)
    private String className;
    @Column(nullable = false)
    private double confidence;
    @Column(nullable = false)
    private boolean violation;
    @Column(name = "camera_id", nullable = false)
    private String cameraId;
    @Column(nullable = false)
    private String zone;
    @Column(name = "site_id", nullable = false)
    private String siteId;
    @Column(name = "evidence_ref")
    private String evidenceRef;
    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected VisionEvent() {}

    public VisionEvent(String eventType, String className, double confidence, boolean violation, String cameraId,
                       String zone, String siteId, String evidenceRef, Instant occurredAt) {
        this.eventType = eventType;
        this.className = className;
        this.confidence = confidence;
        this.violation = violation;
        this.cameraId = cameraId;
        this.zone = zone;
        this.siteId = siteId;
        this.evidenceRef = evidenceRef;
        this.occurredAt = occurredAt;
    }

    public String getId() { return id; }
    public String getEventType() { return eventType; }
    public String getClassName() { return className; }
    public double getConfidence() { return confidence; }
    public boolean isViolation() { return violation; }
    public String getCameraId() { return cameraId; }
    public String getZone() { return zone; }
    public String getSiteId() { return siteId; }
    public String getEvidenceRef() { return evidenceRef; }
    public Instant getOccurredAt() { return occurredAt; }
}
