package com.industrialguard.dto;

import com.industrialguard.model.SensorType;
import com.industrialguard.model.DataSource;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record SensorReadingRequest(
        @NotNull SensorType type,
        @NotNull @DecimalMin("-100.0") @DecimalMax("1000000.0") Double value,
        @NotBlank String siteId,
        @NotBlank String zone,
        Instant recordedAt,
        DataSource dataSource) {
    public SensorReadingRequest(
            SensorType type, Double value, String siteId, String zone, Instant recordedAt) {
        this(type, value, siteId, zone, recordedAt, DataSource.LIVE);
    }
}
