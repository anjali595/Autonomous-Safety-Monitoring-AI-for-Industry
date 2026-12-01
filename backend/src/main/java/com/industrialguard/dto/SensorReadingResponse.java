package com.industrialguard.dto;

import com.industrialguard.model.SensorType;
import com.industrialguard.model.DataSource;
import java.time.Instant;

public record SensorReadingResponse(
        String id, SensorType type, double value, String unit, String zone, String siteId,
        Instant recordedAt, DataSource dataSource) {}
