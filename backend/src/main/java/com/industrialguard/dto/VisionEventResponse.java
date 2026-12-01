package com.industrialguard.dto;

import java.time.Instant;

public record VisionEventResponse(
        String id, String eventType, String className, double confidence, boolean violation,
        String cameraId, String zone, String siteId, String evidenceRef, Instant occurredAt) {}
