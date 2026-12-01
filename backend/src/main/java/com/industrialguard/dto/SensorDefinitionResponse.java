package com.industrialguard.dto;

public record SensorDefinitionResponse(
        String id, String type, String label, String unit, String zone, String siteId, Thresholds thresholds) {
    public record Thresholds(double[] safe, double[] warning, double[] critical) {}
}
