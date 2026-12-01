package com.industrialguard.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record VisionEventRequest(
        @NotBlank String eventType,
        @NotBlank String className,
        @NotNull @DecimalMin("0.0") @DecimalMax("1.0") Double confidence,
        boolean violation,
        @NotBlank String cameraId,
        @NotBlank String zone,
        @NotBlank String siteId,
        String evidenceRef,
        Instant occurredAt) {}
