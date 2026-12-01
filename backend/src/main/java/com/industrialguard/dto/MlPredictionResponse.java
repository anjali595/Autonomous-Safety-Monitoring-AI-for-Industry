package com.industrialguard.dto;

import java.util.Map;

public record MlPredictionResponse(
        Object prediction, String targetName, Map<String, Double> probabilities) {}
