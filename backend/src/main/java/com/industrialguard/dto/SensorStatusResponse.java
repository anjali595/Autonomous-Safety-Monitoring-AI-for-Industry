package com.industrialguard.dto;

import com.industrialguard.model.DataSource;
import java.time.Instant;
import java.util.List;

public record SensorStatusResponse(
        double current, String status, boolean online, Instant lastUpdated, DataSource dataSource,
        List<HistoryPoint> history) {
    public record HistoryPoint(String label, double value, Instant timestamp) {}
}
