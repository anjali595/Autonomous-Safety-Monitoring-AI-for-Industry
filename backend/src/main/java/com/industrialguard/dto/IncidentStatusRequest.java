package com.industrialguard.dto;

import com.industrialguard.model.IncidentStatus;
import jakarta.validation.constraints.NotNull;

public record IncidentStatusRequest(@NotNull IncidentStatus status) {}
