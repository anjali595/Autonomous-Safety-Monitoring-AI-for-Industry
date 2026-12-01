package com.industrialguard.dto;

import jakarta.validation.constraints.NotBlank;

public record IncidentNoteRequest(@NotBlank String author, @NotBlank String text) {}
