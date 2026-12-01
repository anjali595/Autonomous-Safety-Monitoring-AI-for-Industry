package com.industrialguard.dto;

import java.util.List;

public record MlBatchPredictionResponse(List<RowPrediction> predictions) {
    public record RowPrediction(int row, Object prediction, String targetName, java.util.Map<String, Double> probabilities) {}
}
