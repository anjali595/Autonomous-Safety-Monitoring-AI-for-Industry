package com.industrialguard.controller;

import com.industrialguard.dto.MlPredictionRequest;
import com.industrialguard.dto.MlPredictionResponse;
import com.industrialguard.dto.MlBatchPredictionResponse;
import com.industrialguard.dto.BrowserSensorPredictionBatchRequest;
import com.industrialguard.service.DemoDataImportService;
import com.industrialguard.service.MlPredictionService;
import com.industrialguard.service.VisionInferenceService;
import com.industrialguard.service.RiskService;
import com.industrialguard.dto.SensorModelPredictionResponse;
import jakarta.validation.Valid;
import java.util.Map;
import java.util.List;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;
import java.util.ArrayList;

@RestController
@RequestMapping("/api/v1/ml")
public class MlController {
    private final MlPredictionService ml;
    private final VisionInferenceService vision;
    private final DemoDataImportService imports;
    private final RiskService risk;

    public MlController(
            MlPredictionService ml, VisionInferenceService vision, DemoDataImportService imports, RiskService risk) {
        this.ml = ml;
        this.vision = vision;
        this.imports = imports;
        this.risk = risk;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of("enabled", ml.isReady(), "model", "industrialguard_sensor_model.joblib",
                "interface", "Python joblib adapter",
                "visionEnabled", vision.isReady(), "visionModel", "best.pt");
    }

    @PostMapping("/sensor-predictions")
    public MlPredictionResponse predict(@Valid @RequestBody MlPredictionRequest request) {
        return ml.predict(request);
    }

    @PostMapping(value = "/sensor-predictions/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public MlBatchPredictionResponse predictImportedSensorData(
            @RequestParam("file") MultipartFile file, @RequestParam("siteId") String siteId) {
        var predictions = ml.predictBatch(imports.parseModelFeatures(file), siteId);
        risk.recalculate(siteId);
        var rows = new ArrayList<MlBatchPredictionResponse.RowPrediction>();
        for (int i = 0; i < predictions.size(); i++) {
            MlPredictionResponse prediction = predictions.get(i);
            rows.add(new MlBatchPredictionResponse.RowPrediction(i + 1, prediction.prediction(),
                    prediction.targetName(), prediction.probabilities()));
        }
        return new MlBatchPredictionResponse(rows);
    }

    @PostMapping("/sensor-predictions/browser")
    public List<SensorModelPredictionResponse> recordBrowserSensorPredictions(
            @Valid @RequestBody BrowserSensorPredictionBatchRequest request) {
        List<SensorModelPredictionResponse> stored = ml.recordBrowserPredictions(request);
        risk.recalculate(request.siteId().trim());
        return stored;
    }

    @GetMapping("/sensor-predictions/history")
    public List<SensorModelPredictionResponse> predictionHistory(@RequestParam("siteId") String siteId) {
        return ml.history(siteId);
    }
}
