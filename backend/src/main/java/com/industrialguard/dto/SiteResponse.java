package com.industrialguard.dto;

import java.time.Instant;

public record SiteResponse(String id, String name, String location, Instant createdAt) {}
