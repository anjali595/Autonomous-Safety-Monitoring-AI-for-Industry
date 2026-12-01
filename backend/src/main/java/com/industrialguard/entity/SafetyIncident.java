package com.industrialguard.entity;

import com.industrialguard.model.IncidentStatus;
import com.industrialguard.model.Severity;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "incidents", indexes = @Index(name = "idx_incident_status_time", columnList = "incident_status, created_at"))
public class SafetyIncident {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    @Column(name = "incident_number", nullable = false, unique = true)
    private String incidentNumber;
    @Column(nullable = false)
    private String type;
    @Enumerated(EnumType.STRING)
    @Column(name = "incident_severity", nullable = false)
    private Severity severity;
    @Column(name = "site_id", nullable = false)
    private String siteId;
    @Column(nullable = false)
    private String zone;
    @Column(nullable = false, length = 4000)
    private String description;
    @Column(name = "assigned_to")
    private String assignedTo;
    @Enumerated(EnumType.STRING)
    @Column(name = "incident_status", nullable = false)
    private IncidentStatus status;
    @Column(name = "notes_json", nullable = false, length = 12000)
    private String notesJson;
    @Column(name = "timeline_json", nullable = false, length = 12000)
    private String timelineJson;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected SafetyIncident() {}

    public SafetyIncident(String incidentNumber, String type, Severity severity, String siteId, String zone,
                          String description, String assignedTo, IncidentStatus status, String notesJson,
                          String timelineJson, Instant createdAt, Instant updatedAt) {
        this.incidentNumber = incidentNumber;
        this.type = type;
        this.severity = severity;
        this.siteId = siteId;
        this.zone = zone;
        this.description = description;
        this.assignedTo = assignedTo;
        this.status = status;
        this.notesJson = notesJson;
        this.timelineJson = timelineJson;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public String getId() { return id; }
    public String getIncidentNumber() { return incidentNumber; }
    public String getType() { return type; }
    public Severity getSeverity() { return severity; }
    public String getSiteId() { return siteId; }
    public String getZone() { return zone; }
    public String getDescription() { return description; }
    public String getAssignedTo() { return assignedTo; }
    public IncidentStatus getStatus() { return status; }
    public String getNotesJson() { return notesJson; }
    public String getTimelineJson() { return timelineJson; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setSeverity(Severity severity) { this.severity = severity; }
    public void setStatus(IncidentStatus status) { this.status = status; }
    public void setAssignedTo(String assignedTo) { this.assignedTo = assignedTo; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public void setNotesJson(String notesJson) { this.notesJson = notesJson; }
    public void setTimelineJson(String timelineJson) { this.timelineJson = timelineJson; }
}
