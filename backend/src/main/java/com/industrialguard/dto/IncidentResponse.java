package com.industrialguard.dto;

import com.industrialguard.model.IncidentStatus;
import com.industrialguard.model.Severity;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;

public record IncidentResponse(
        String id, String type, Severity severity, String siteId, String zone, Instant createdAt, Instant updatedAt,
        String assignedTo, IncidentStatus status, String description, JsonNode sensorContext,
        JsonNode visionContext, JsonNode notes, JsonNode timeline) {}
