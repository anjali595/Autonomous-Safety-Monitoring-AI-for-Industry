package com.industrialguard.event;

import com.industrialguard.model.Severity;
import java.time.Instant;

public record AlertCreatedEvent(
        String alertId,
        Severity severity,
        String title,
        String source,
        String sourceType,
        String zone,
        String siteId,
        Instant createdAt,
        String recommendation,
        String contextJson) {}
