package com.industrialguard.dto;

import java.util.List;

public record SafetySettingsResponse(
        boolean emailNotificationsEnabled,
        boolean emailDeliveryConfigured,
        List<SafetyOfficerResponse> officers,
        List<EmergencyContactResponse> emergencyContacts) {}
