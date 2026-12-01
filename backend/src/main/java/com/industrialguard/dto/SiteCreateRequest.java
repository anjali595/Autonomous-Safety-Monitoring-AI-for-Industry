package com.industrialguard.dto;

import jakarta.validation.constraints.Size;

public record SiteCreateRequest(
        @jakarta.validation.constraints.NotBlank @Size(max = 120) String name,
        @Size(max = 160) String location) {}
