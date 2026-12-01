package com.industrialguard.dto;

import com.industrialguard.model.Severity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record IncidentCreateRequest(
        @NotBlank String type,
        @NotNull Severity severity,
        @NotBlank String siteId,
        @NotBlank String zone,
        @NotBlank String description,
        String assignedTo) {}
