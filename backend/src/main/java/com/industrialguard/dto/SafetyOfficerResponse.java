package com.industrialguard.dto;

import com.industrialguard.model.SafetyOfficerSeverity;

public record SafetyOfficerResponse(
        String id, String name, String email, String role, SafetyOfficerSeverity minimumSeverity,
        int escalationOrder, String siteId, boolean enabled, boolean primaryContact) {}
