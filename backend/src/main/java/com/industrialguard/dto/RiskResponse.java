package com.industrialguard.dto;

import com.industrialguard.model.RiskLevel;
import java.time.Instant;
import java.util.List;

public record RiskResponse(
        int score,
        RiskLevel state,
        Instant timestamp,
        String explanation,
        List<Contribution> contributing,
        List<SensorStatusResponse.HistoryPoint> history) {
    public record Contribution(String signal, String weight) {}
}
