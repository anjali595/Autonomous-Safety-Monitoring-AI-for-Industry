package com.industrialguard.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.industrialguard.dto.BrowserSensorPredictionBatchRequest;
import com.industrialguard.dto.MlPredictionRequest;
import com.industrialguard.dto.MlPredictionResponse;
import com.industrialguard.dto.SensorModelPredictionResponse;
import com.industrialguard.entity.SensorModelPrediction;
import com.industrialguard.exception.MlIntegrationException;
import com.industrialguard.repository.SensorModelPredictionRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class MlPredictionService {
    private final ObjectMapper objectMapper;
    private final JsonService json;
    private final SensorModelPredictionRepository predictions;
    private final boolean enabled;
    private final String python;
    private final Path script;
    private final Path model;
    private final long timeoutSeconds;

    public MlPredictionService(ObjectMapper objectMapper, JsonService json,
            SensorModelPredictionRepository predictions,
            @Value("${industrialguard.ml.enabled:false}") boolean enabled,
            @Value("${industrialguard.ml.python:python}") String python,
            @Value("${industrialguard.ml.script:./ml/predict.py}") String script,
            @Value("${industrialguard.ml.model:../industrialguard_sensor_model.joblib}") String model,
            @Value("${industrialguard.ml.timeout-seconds:20}") long timeoutSeconds) {
        this.objectMapper = objectMapper;
        this.json = json;
        this.predictions = predictions;
        this.enabled = enabled;
        this.python = python;
        this.script = Path.of(script);
        this.model = Path.of(model);
        this.timeoutSeconds = timeoutSeconds;
    }

    public boolean isReady() {
        return enabled && Files.isRegularFile(script) && Files.isRegularFile(model);
    }

    public MlPredictionResponse predict(MlPredictionRequest request) {
        byte[] payload;
        try {
            payload = objectMapper.writeValueAsBytes(request);
        } catch (JsonProcessingException exception) {
            throw new MlIntegrationException("Could not encode the ML inference request", 502);
        }
        return execute(payload, MlPredictionResponse.class);
    }

    public List<MlPredictionResponse> predictBatch(List<Map<String, Double>> featureRows) {
        if (featureRows == null || featureRows.isEmpty()) {
            throw new IllegalArgumentException("At least one model feature row is required");
        }
        if (featureRows.size() > 100) {
            throw new IllegalArgumentException("A maximum of 100 model rows can be predicted at once");
        }

        byte[] payload;
        try {
            payload = objectMapper.writeValueAsBytes(Map.of(
                    "records", featureRows.stream()
                            .map(features -> Map.of("features", features))
                            .toList()));
        } catch (JsonProcessingException exception) {
            throw new MlIntegrationException("Could not encode the ML inference request", 502);
        }

        BatchPredictionResult result = execute(payload, BatchPredictionResult.class);
        if (result.predictions() == null || result.predictions().size() != featureRows.size()) {
            throw new MlIntegrationException("ML adapter returned an incomplete batch response", 502);
        }
        return result.predictions();
    }

    @org.springframework.transaction.annotation.Transactional
    public List<MlPredictionResponse> predictBatch(List<Map<String, Double>> featureRows, String siteId) {
        if (siteId == null || siteId.isBlank()) {
            throw new IllegalArgumentException("siteId is required to store model predictions");
        }
        List<MlPredictionResponse> results = predictBatch(featureRows);
        Instant predictedAt = Instant.now();
        List<SensorModelPrediction> stored = new ArrayList<>();
        for (int i = 0; i < results.size(); i++) {
            MlPredictionResponse result = results.get(i);
            stored.add(new SensorModelPrediction(
                    siteId.trim(), String.valueOf(result.prediction()), result.targetName(),
                    json.write(result.probabilities()), json.write(featureRows.get(i)), predictedAt));
        }
        predictions.saveAll(stored);
        return results;
    }

    @org.springframework.transaction.annotation.Transactional
    public List<SensorModelPredictionResponse> recordBrowserPredictions(
            BrowserSensorPredictionBatchRequest request) {
        Instant predictedAt = Instant.now();
        List<SensorModelPrediction> stored = predictions.saveAll(request.predictions().stream()
                .map(item -> new SensorModelPrediction(
                        request.siteId().trim(), item.prediction(), item.targetName(),
                        json.write(item.probabilities()), json.write(item.features()), predictedAt))
                .toList());
        return stored.stream().map(this::response).toList();
    }

    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public List<SensorModelPredictionResponse> history(String siteId) {
        if (siteId == null || siteId.isBlank()) {
            throw new IllegalArgumentException("siteId is required to retrieve site model predictions");
        }
        return predictions.findTop100BySiteIdOrderByPredictedAtDesc(siteId).stream()
                .map(this::response)
                .toList();
    }

    private SensorModelPredictionResponse response(SensorModelPrediction item) {
        return new SensorModelPredictionResponse(
                item.getId(), item.getSiteId(), item.getPrediction(), item.getTargetName(),
                doubleMap(json.read(item.getProbabilitiesJson())),
                doubleMap(json.read(item.getFeaturesJson())), item.getPredictedAt());
    }

    private Map<String, Double> doubleMap(com.fasterxml.jackson.databind.JsonNode node) {
        Map<String, Double> result = new LinkedHashMap<>();
        if (node == null || !node.isObject()) return result;
        node.fields().forEachRemaining(entry -> result.put(entry.getKey(), entry.getValue().doubleValue()));
        return result;
    }

    private <T> T execute(byte[] payload, Class<T> responseType) {
        if (!enabled) {
            throw new MlIntegrationException("ML integration is disabled; set ML_ENABLED=true to enable it", 503);
        }
        if (!Files.isRegularFile(script) || !Files.isRegularFile(model)) {
            throw new MlIntegrationException("The configured ML adapter script or model artifact was not found", 503);
        }

        Process process;
        try {
            process = new ProcessBuilder(python, script.toString(), model.toString()).start();
        } catch (IOException exception) {
            throw new MlIntegrationException("Could not start the configured Python interpreter", 503);
        }

        CompletableFuture<String> stdout = CompletableFuture.supplyAsync(() -> read(process.getInputStream()));
        CompletableFuture<String> stderr = CompletableFuture.supplyAsync(() -> read(process.getErrorStream()));
        try {
            process.getOutputStream().write(payload);
            process.getOutputStream().close();
            if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new MlIntegrationException("ML inference exceeded its configured timeout", 504);
            }
            String output = stdout.get(timeoutSeconds, TimeUnit.SECONDS);
            String error = stderr.get(timeoutSeconds, TimeUnit.SECONDS);
            if (process.exitValue() != 0) {
                throw new MlIntegrationException(error.isBlank() ? "ML inference failed" : error.trim(), 422);
            }
            return objectMapper.readValue(output, responseType);
        } catch (JsonProcessingException exception) {
            throw new MlIntegrationException("ML adapter returned an invalid response", 502);
        } catch (IOException | InterruptedException exception) {
            process.destroyForcibly();
            if (exception instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new MlIntegrationException("Could not complete ML inference: " + exception.getMessage(), 502);
        } catch (TimeoutException exception) {
            process.destroyForcibly();
            throw new MlIntegrationException("Could not read the ML inference response before timeout", 504);
        } catch (java.util.concurrent.ExecutionException exception) {
            process.destroyForcibly();
            throw new MlIntegrationException("Could not read the ML adapter output", 502);
        }
    }

    private String read(java.io.InputStream stream) {
        try (stream) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new java.util.concurrent.CompletionException(exception);
        }
    }

    private record BatchPredictionResult(List<MlPredictionResponse> predictions) {}
}
