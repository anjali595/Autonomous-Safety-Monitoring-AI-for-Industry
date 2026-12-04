package com.industrialguard.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record UpdateSafetySettingsRequest(
        @NotNull Boolean emailNotificationsEnabled,
        @NotEmpty @Size(max = 50) List<@Valid SafetyOfficerInput> officers,
        @NotNull @Size(max = 50) List<@Valid EmergencyContactInput> emergencyContacts) {}
