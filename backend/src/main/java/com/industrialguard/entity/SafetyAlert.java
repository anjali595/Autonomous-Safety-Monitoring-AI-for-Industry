package com.industrialguard.entity;

import com.industrialguard.model.AlertStatus;
import com.industrialguard.model.Severity;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "alerts", indexes = {
        @Index(name = "idx_alert_status_time", columnList = "alert_status, created_at"),
        @Index(name = "idx_alert_site_status_time", columnList = "site_id, alert_status, created_at")
})
public class SafetyAlert {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    @Enumerated(EnumType.STRING)
    @Column(name = "alert_severity", nullable = false)
    private Severity severity;
    @Column(nullable = false)
    private String title;
    @Column(nullable = false)
    private String source;
    @Column(name = "source_type", nullable = false)
    private String sourceType;
    @Column(nullable = false)
    private String zone;
    @Column(name = "site_id", nullable = false)
    private String siteId;
    @Enumerated(EnumType.STRING)
    @Column(name = "alert_status", nullable = false)
    private AlertStatus status;
    @Column(length = 2000)
    private String recommendation;
    @Column(name = "context_json", length = 2000)
    private String contextJson;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected SafetyAlert() {}

    public SafetyAlert(Severity severity, String title, String source, String sourceType, String zone, String siteId,
                       AlertStatus status, String recommendation, String contextJson, Instant createdAt) {
        this.severity = severity;
        this.title = title;
        this.source = source;
        this.sourceType = sourceType;
        this.zone = zone;
        this.siteId = siteId;
        this.status = status;
        this.recommendation = recommendation;
        this.contextJson = contextJson;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public Severity getSeverity() { return severity; }
    public String getTitle() { return title; }
    public String getSource() { return source; }
    public String getSourceType() { return sourceType; }
    public String getZone() { return zone; }
    public String getSiteId() { return siteId; }
    public AlertStatus getStatus() { return status; }
    public String getRecommendation() { return recommendation; }
    public String getContextJson() { return contextJson; }
    public Instant getCreatedAt() { return createdAt; }
    public void setStatus(AlertStatus status) { this.status = status; }
}
