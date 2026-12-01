package com.industrialguard.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.Map;

public record MlPredictionRequest(@NotEmpty Map<String, @NotNull Double> features) {}
