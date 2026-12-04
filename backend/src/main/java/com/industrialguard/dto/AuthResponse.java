package com.industrialguard.dto;

public record AuthResponse(String accessToken, long expiresIn, AuthUserResponse user) {}
