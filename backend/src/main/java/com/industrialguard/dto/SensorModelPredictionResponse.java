package com.industrialguard.dto;

import java.time.Instant;
import java.util.Map;

public record SensorModelPredictionResponse(
        String id, String siteId, String prediction, String targetName,
        Map<String, Double> probabilities, Map<String, Double> features, Instant predictedAt) {}
