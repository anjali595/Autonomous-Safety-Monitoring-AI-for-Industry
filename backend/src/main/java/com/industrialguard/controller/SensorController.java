package com.industrialguard.controller;

import com.industrialguard.dto.*;
import com.industrialguard.model.SensorType;
import com.industrialguard.service.SensorRules;
import com.industrialguard.service.SensorService;
import com.industrialguard.service.DemoDataImportService;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/sensors")
public class SensorController {
    private final SensorService sensors;
    private final DemoDataImportService imports;

    public SensorController(SensorService sensors, DemoDataImportService imports) {
        this.sensors = sensors;
        this.imports = imports;
    }

    @PostMapping("/readings")
    @ResponseStatus(HttpStatus.CREATED)
    public SensorReadingResponse ingest(@Valid @RequestBody SensorReadingRequest request) {
        return sensors.ingest(request);
    }

    @PostMapping(value = "/readings/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public SensorImportResponse importDemoReadings(
            @RequestParam("file") MultipartFile file,
            @RequestParam(name = "siteId", required = false) String siteId) {
        List<SensorReadingResponse> imported = imports.importSensorReadings(file, siteId);
        return new SensorImportResponse(imported.size(), "DEMO", imported);
    }

    @PostMapping("/readings/demo")
    public SensorImportResponse ingestDemoReadings(@RequestBody List<SensorReadingRequest> requests) {
        List<SensorReadingResponse> imported = sensors.ingestDemo(requests);
        return new SensorImportResponse(imported.size(), "DEMO", imported);
    }

    @GetMapping("/readings")
    public List<SensorReadingResponse> history(
            @RequestParam(name = "type", required = false) SensorType type,
            @RequestParam(name = "from", required = false) Instant from,
            @RequestParam(name = "to", required = false) Instant to,
            @RequestParam(name = "siteId", required = false) String siteId) {
        return sensors.history(type, from, to, siteId);
    }

    @GetMapping("/latest")
    public Map<String, SensorStatusResponse> latest(@RequestParam(name = "siteId", required = false) String siteId) {
        return sensors.latest(siteId);
    }

    @GetMapping("/definitions")
    public List<SensorDefinitionResponse> definitions(
            @RequestParam(name = "siteId", required = false) String siteId) {
        String currentSiteId = siteId == null || siteId.isBlank() ? "plant-a" : siteId;
        return List.of(
                definition(SensorType.temperature, "temp-01", "Temperature", "Zone A — Assembly Line", currentSiteId, 15, 35, 35, 45, 45, 200),
                definition(SensorType.humidity, "hum-01", "Humidity", "Zone A — Assembly Line", currentSiteId, 30, 60, 60, 75, 75, 100),
                definition(SensorType.gas, "gas-01", "Gas Level", "Zone C — Chemical Storage", currentSiteId, 0, 50, 50, 80, 80, 1_000_000),
                definition(SensorType.smoke, "smoke-01", "Smoke Density", "Zone B — Welding Bay", currentSiteId, 0, 15, 15, 30, 30, 100),
                definition(SensorType.mq2, "mq2-01", "MQ-2 Raw Signal", "Zone C — Chemical Storage", currentSiteId,
                        0, 4095, 0, 4095, 0, 4095));
    }

    private SensorDefinitionResponse definition(
            SensorType type, String id, String label, String zone, String siteId, double safeLow, double safeHigh,
            double warningLow, double warningHigh, double criticalLow, double criticalHigh) {
        return new SensorDefinitionResponse(id, type.name(), label, SensorRules.unit(type), zone, siteId,
                new SensorDefinitionResponse.Thresholds(new double[] {safeLow, safeHigh},
                        new double[] {warningLow, warningHigh}, new double[] {criticalLow, criticalHigh}));
    }
}
