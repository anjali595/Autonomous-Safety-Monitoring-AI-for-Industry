package com.industrialguard.dto;

import com.industrialguard.model.SafetyOfficerSeverity;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SafetyOfficerInput(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(max = 80) String role,
        @NotNull SafetyOfficerSeverity minimumSeverity,
        @Min(1) int escalationOrder,
        @Size(max = 100) String siteId,
        boolean enabled,
        boolean primaryContact) {}
