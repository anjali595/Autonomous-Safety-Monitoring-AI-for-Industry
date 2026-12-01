package com.industrialguard.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.industrialguard.dto.*;
import com.industrialguard.entity.SafetyIncident;
import com.industrialguard.exception.NotFoundException;
import com.industrialguard.model.IncidentStatus;
import com.industrialguard.model.Severity;
import com.industrialguard.repository.SafetyIncidentRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IncidentService {
    private final SafetyIncidentRepository incidents;
    private final JsonService json;

    public IncidentService(SafetyIncidentRepository incidents, JsonService json) {
        this.incidents = incidents;
        this.json = json;
    }

    @Transactional
    public IncidentResponse create(IncidentCreateRequest request) {
        Instant now = Instant.now();
        String number = "INC-" + LocalDate.now(ZoneOffset.UTC).getYear() + "-"
                + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        IncidentStatus status = request.assignedTo() == null || request.assignedTo().isBlank()
                ? IncidentStatus.open : IncidentStatus.assigned;
        List<Map<String, String>> timeline = new ArrayList<>();
        timeline.add(entry("Incident created", now, "created"));
        if (status == IncidentStatus.assigned) {
            timeline.add(entry("Assigned to " + request.assignedTo().trim(), now, "assigned"));
        }
        SafetyIncident saved = incidents.save(new SafetyIncident(number, request.type().trim(), request.severity(),
                request.siteId().trim(), request.zone().trim(), request.description().trim(),
                request.assignedTo() == null || request.assignedTo().isBlank() ? null : request.assignedTo().trim(),
                status, "[]", json.write(timeline), now, now));
        return response(saved);
    }

    @Transactional(readOnly = true)
    public List<IncidentResponse> list(Severity severity, IncidentStatus status, String siteId) {
        return (siteId == null
                ? incidents.findAllByOrderByCreatedAtDesc()
                : incidents.findAllBySiteIdOrderByCreatedAtDesc(siteId)).stream()
                .filter(incident -> severity == null || incident.getSeverity() == severity)
                .filter(incident -> status == null || incident.getStatus() == status)
                .map(this::response)
                .toList();
    }

    @Transactional(readOnly = true)
    public IncidentResponse get(String id) {
        return get(id, null);
    }

    @Transactional(readOnly = true)
    public IncidentResponse get(String id, String siteId) {
        SafetyIncident incident = require(id);
        if (siteId != null && !siteId.equals(incident.getSiteId())) {
            throw new NotFoundException("Incident not found: " + id);
        }
        return response(incident);
    }

    @Transactional
    public IncidentResponse updateStatus(String id, IncidentStatus status) {
        SafetyIncident incident = require(id);
        if (incident.getStatus() == IncidentStatus.resolved && status != IncidentStatus.resolved) {
            throw new IllegalArgumentException("Resolved incidents cannot be reopened");
        }
        Instant now = Instant.now();
        incident.setStatus(status);
        incident.setUpdatedAt(now);
        appendTimeline(incident, "Status changed to " + status, now, status.name());
        return response(incidents.save(incident));
    }

    @Transactional
    public IncidentResponse assign(String id, String assignee) {
        SafetyIncident incident = require(id);
        if (incident.getStatus() == IncidentStatus.resolved) {
            throw new IllegalArgumentException("Resolved incidents cannot be assigned");
        }
        Instant now = Instant.now();
        incident.setAssignedTo(assignee.trim());
        incident.setStatus(IncidentStatus.assigned);
        incident.setUpdatedAt(now);
        appendTimeline(incident, "Assigned to " + assignee.trim(), now, "assigned");
        return response(incidents.save(incident));
    }

    @Transactional
    public IncidentResponse addNote(String id, String author, String text) {
        SafetyIncident incident = require(id);
        Instant now = Instant.now();
        ArrayNode notes = array(incident.getNotesJson());
        notes.add(jsonNode(Map.of("author", author.trim(), "text", text.trim(), "timestamp", now.toString())));
        incident.setNotesJson(json.write(notes));
        incident.setUpdatedAt(now);
        appendTimeline(incident, "Note added by " + author.trim(), now, "note");
        return response(incidents.save(incident));
    }

    @Transactional
    public IncidentResponse escalate(String id) {
        SafetyIncident incident = require(id);
        if (incident.getStatus() == IncidentStatus.resolved) {
            throw new IllegalArgumentException("Resolved incidents cannot be escalated");
        }
        Instant now = Instant.now();
        incident.setSeverity(Severity.critical);
        incident.setStatus(IncidentStatus.open);
        incident.setUpdatedAt(now);
        appendTimeline(incident, "Incident escalated", now, "escalated");
        return response(incidents.save(incident));
    }

    private SafetyIncident require(String id) {
        return incidents.findByIncidentNumber(id)
                .orElseThrow(() -> new NotFoundException("Incident not found: " + id));
    }

    private IncidentResponse response(SafetyIncident incident) {
        return new IncidentResponse(incident.getIncidentNumber(), incident.getType(), incident.getSeverity(),
                incident.getSiteId(), incident.getZone(), incident.getCreatedAt(), incident.getUpdatedAt(),
                incident.getAssignedTo(), incident.getStatus(), incident.getDescription(), null, null,
                json.read(incident.getNotesJson()), json.read(incident.getTimelineJson()));
    }

    private void appendTimeline(SafetyIncident incident, String event, Instant at, String type) {
        ArrayNode timeline = array(incident.getTimelineJson());
        timeline.add(jsonNode(entry(event, at, type)));
        incident.setTimelineJson(json.write(timeline));
    }

    private ArrayNode array(String stored) {
        JsonNode node = json.read(stored);
        if (node == null || !node.isArray()) throw new IllegalStateException("Persisted incident history is not an array");
        return (ArrayNode) node.deepCopy();
    }

    private JsonNode jsonNode(Object value) {
        return json.read(json.write(value));
    }

    private Map<String, String> entry(String event, Instant at, String type) {
        return Map.of("event", event, "timestamp", at.toString(), "type", type);
    }
}
