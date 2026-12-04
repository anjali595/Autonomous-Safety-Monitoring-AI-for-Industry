package com.industrialguard.dto;

public record EmergencyContactResponse(
        String id, String name, String category, String phone, String notes, String siteId, boolean enabled) {}
