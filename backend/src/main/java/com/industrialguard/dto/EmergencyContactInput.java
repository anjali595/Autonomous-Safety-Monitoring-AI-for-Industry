package com.industrialguard.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record EmergencyContactInput(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 60) String category,
        @NotBlank @Pattern(regexp = "[0-9+() .-]{3,32}") String phone,
        @Size(max = 500) String notes,
        @Size(max = 100) String siteId,
        boolean enabled) {}
