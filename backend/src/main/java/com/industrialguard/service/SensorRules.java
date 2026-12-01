package com.industrialguard.service;

import com.industrialguard.model.SensorType;
import com.industrialguard.model.Severity;

public final class SensorRules {
    private SensorRules() {}

    public static Severity severity(SensorType type, double value) {
        return switch (type) {
            case temperature -> value >= 45 ? Severity.critical : value >= 35 || value < 15 ? Severity.warning : Severity.safe;
            case humidity -> value >= 75 ? Severity.critical : value >= 60 || value < 30 ? Severity.warning : Severity.safe;
            case gas -> value >= 80 ? Severity.critical : value >= 50 ? Severity.warning : Severity.safe;
            case smoke -> value >= 30 ? Severity.critical : value >= 15 ? Severity.warning : Severity.safe;
            case mq2 -> Severity.safe;
        };
    }

    public static void validateValue(SensorType type, double value) {
        if (!Double.isFinite(value)) throw new IllegalArgumentException("Sensor value must be finite");
        boolean valid = switch (type) {
            case temperature -> value >= -50 && value <= 200;
            case humidity, smoke -> value >= 0 && value <= 100;
            case gas -> value >= 0 && value <= 1_000_000;
            case mq2 -> value >= 0 && value <= 4095;
        };
        if (!valid) throw new IllegalArgumentException("Sensor value is outside the supported range for " + type);
    }

    public static String unit(SensorType type) {
        return switch (type) {
            case temperature -> "°C";
            case humidity, smoke -> "%";
            case gas -> "ppm";
            case mq2 -> "ADC counts";
        };
    }

    public static String defaultZone(SensorType type) {
        return switch (type) {
            case temperature, humidity -> "Zone A — Assembly Line";
            case gas -> "Zone C — Chemical Storage";
            case smoke -> "Zone B — Welding Bay";
            case mq2 -> "Zone C — Chemical Storage";
        };
    }
}
