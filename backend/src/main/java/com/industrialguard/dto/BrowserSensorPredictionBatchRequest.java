package com.industrialguard.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;

public record BrowserSensorPredictionBatchRequest(
        @NotBlank String siteId,
        @NotEmpty @Size(max = 100) List<@Valid Prediction> predictions) {
    public record Prediction(
            @NotBlank @Size(max = 100) String prediction,
            @Size(max = 160) String targetName,
            @NotEmpty @Size(max = 20) Map<String, @NotNull Double> probabilities,
            @NotEmpty @Size(max = 100) Map<String, @NotNull Double> features) {}
}
