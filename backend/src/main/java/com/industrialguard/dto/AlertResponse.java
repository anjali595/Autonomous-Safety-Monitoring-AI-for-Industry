package com.industrialguard.dto;

import com.industrialguard.model.AlertStatus;
import com.industrialguard.model.Severity;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;

public record AlertResponse(
        String id, Severity severity, String title, String source, String sourceType, String zone, String siteId,
        Instant timestamp, AlertStatus status, JsonNode sensorContext, JsonNode cvContext, String recommendation) {}
