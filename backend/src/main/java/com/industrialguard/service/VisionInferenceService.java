package com.industrialguard.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.industrialguard.dto.VisionEventRequest;
import com.industrialguard.dto.VisionPredictionResponse;
import com.industrialguard.exception.MlIntegrationException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class VisionInferenceService {
    private static final long MAX_IMAGE_BYTES = 10L * 1024 * 1024;
    private static final long MAX_VIDEO_BYTES = 100L * 1024 * 1024;
    private final ObjectMapper objectMapper;
    private final VisionEventService events;
    private final boolean enabled;
    private final String python;
    private final Path script;
    private final Path model;
    private final long timeoutSeconds;

    public VisionInferenceService(
            ObjectMapper objectMapper,
            VisionEventService events,
            @Value("${industrialguard.ml.enabled:false}") boolean enabled,
            @Value("${industrialguard.ml.python:python}") String python,
            @Value("${industrialguard.ml.vision-script:./ml/predict_yolo.py}") String script,
            @Value("${industrialguard.ml.vision-model:../best.pt}") String model,
            @Value("${industrialguard.ml.vision-timeout-seconds:120}") long timeoutSeconds) {
        this.objectMapper = objectMapper;
        this.events = events;
        this.enabled = enabled;
        this.python = python;
        this.script = Path.of(script);
        this.model = Path.of(model);
        this.timeoutSeconds = timeoutSeconds;
    }

    public boolean isReady() {
        return enabled && Files.isRegularFile(script) && Files.isRegularFile(model);
    }

    @Transactional
    public VisionPredictionResponse predict(
            MultipartFile media, String cameraId, String zone, String siteId) {
        if (!enabled) {
            throw new MlIntegrationException("ML integration is disabled; set ML_ENABLED=true to enable it", 503);
        }
        if (!Files.isRegularFile(script) || !Files.isRegularFile(model)) {
            throw new MlIntegrationException("The configured YOLO adapter script or model artifact was not found", 503);
        }
        if (media == null || media.isEmpty()) throw new IllegalArgumentException("An image or video file is required");

        String extension = mediaExtension(media);
        String mediaType = extension.startsWith(".") && isVideo(extension) ? "video" : "image";
        long maximumSize = mediaType.equals("video") ? MAX_VIDEO_BYTES : MAX_IMAGE_BYTES;
        if (media.getSize() > maximumSize) {
            throw new IllegalArgumentException(mediaType.equals("video")
                    ? "Videos must not exceed 100 MB" : "Images must not exceed 10 MB");
        }

        Path temporaryMedia = copyUpload(media, extension);
        try {
            InferenceResult inference = infer(temporaryMedia, mediaType);
            Instant processingAt = Instant.now();
            List<VisionEventRequest> eventRequests = new ArrayList<>();
            for (RawDetection prediction : inference.detections()) {
                boolean violation = isViolation(prediction.className());
                Instant occurredAt = mediaType.equals("video")
                        ? processingAt.minusMillis(Math.max(0,
                                (long) ((inference.durationSeconds() - prediction.timestampSeconds()) * 1000)))
                        : processingAt;
                String evidenceRef = mediaType.equals("video")
                        ? String.format(Locale.ROOT, "video-frame-%.2fs", prediction.timestampSeconds())
                        : null;
                eventRequests.add(new VisionEventRequest(
                        "ppe_detection", prediction.className(), prediction.confidence(), violation,
                        cameraId, zone, siteId, evidenceRef, occurredAt));
            }

            var persistedEvents = events.ingestBatch(eventRequests);
            List<VisionPredictionResponse.Detection> detections = new ArrayList<>();
            for (int i = 0; i < inference.detections().size(); i++) {
                RawDetection prediction = inference.detections().get(i);
                detections.add(new VisionPredictionResponse.Detection(
                        prediction.classId(), prediction.className(), prediction.confidence(),
                        prediction.boundingBox(), isViolation(prediction.className()),
                        persistedEvents.get(i).getId(), prediction.timestampSeconds()));
            }
            return new VisionPredictionResponse(
                    cameraId, zone, siteId, mediaType, inference.durationSeconds(),
                    inference.sampledFrames(), detections.size(), detections);
        } finally {
            try {
                Files.deleteIfExists(temporaryMedia);
            } catch (IOException exception) {
                throw new MlIntegrationException("Could not remove the temporary inference file", 500);
            }
        }
    }

    private Path copyUpload(MultipartFile media, String extension) {
        Path temporaryMedia = null;
        try {
            temporaryMedia = Files.createTempFile("industrialguard-upload-", extension);
            try (var input = media.getInputStream()) {
                Files.copy(input, temporaryMedia, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            return temporaryMedia;
        } catch (IOException exception) {
            if (temporaryMedia != null) {
                try {
                    Files.deleteIfExists(temporaryMedia);
                } catch (IOException cleanupException) {
                    exception.addSuppressed(cleanupException);
                }
            }
            throw new MlIntegrationException("Could not read the uploaded media file", 400);
        }
    }

    private InferenceResult infer(Path media, String mediaType) {
        Process process;
        try {
            process = new ProcessBuilder(
                    python, script.toString(), model.toString(), media.toString(), mediaType).start();
        } catch (IOException exception) {
            throw new MlIntegrationException("Could not start the configured Python interpreter", 503);
        }

        CompletableFuture<String> stdout = CompletableFuture.supplyAsync(() -> read(process.getInputStream()));
        CompletableFuture<String> stderr = CompletableFuture.supplyAsync(() -> read(process.getErrorStream()));
        try {
            if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new MlIntegrationException("YOLO inference exceeded its configured timeout", 504);
            }
            String output = stdout.get(timeoutSeconds, TimeUnit.SECONDS);
            String error = stderr.get(timeoutSeconds, TimeUnit.SECONDS);
            if (process.exitValue() != 0) {
                int status = error.contains("dependencies are unavailable") ? 503 : 422;
                throw new MlIntegrationException(error.isBlank() ? "YOLO inference failed" : error.trim(), status);
            }
            return objectMapper.readValue(output, InferenceResult.class);
        } catch (JsonProcessingException exception) {
            throw new MlIntegrationException("YOLO adapter returned an invalid response", 502);
        } catch (InterruptedException exception) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new MlIntegrationException("Could not complete YOLO inference: " + exception.getMessage(), 502);
        } catch (TimeoutException exception) {
            process.destroyForcibly();
            throw new MlIntegrationException("Could not read the YOLO response before timeout", 504);
        } catch (java.util.concurrent.ExecutionException exception) {
            process.destroyForcibly();
            throw new MlIntegrationException("Could not read the YOLO adapter output", 502);
        }
    }

    private String mediaExtension(MultipartFile media) {
        String filename = media.getOriginalFilename();
        if (filename == null || filename.lastIndexOf('.') < 0) {
            throw new IllegalArgumentException("Uploaded file must have a supported image or video extension");
        }
        String extension = filename.substring(filename.lastIndexOf('.')).toLowerCase(Locale.ROOT);
        if (List.of(".jpg", ".jpeg", ".png", ".webp", ".bmp",
                ".mp4", ".mov", ".avi", ".mkv", ".webm").contains(extension)) {
            return extension;
        }
        throw new IllegalArgumentException("Supported images: JPEG, PNG, WebP, BMP. Videos: MP4, MOV, AVI, MKV, WebM");
    }

    private boolean isVideo(String extension) {
        return List.of(".mp4", ".mov", ".avi", ".mkv", ".webm").contains(extension);
    }

    private boolean isViolation(String className) {
        String normalized = className.toLowerCase(Locale.ROOT).replace('_', '-');
        return normalized.equals("no-helmet") || normalized.equals("no-vest");
    }

    private String read(java.io.InputStream stream) {
        try (stream) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new java.util.concurrent.CompletionException(exception);
        }
    }

    private record InferenceResult(
            String mediaType, double durationSeconds, int sampledFrames, List<RawDetection> detections) {}

    private record RawDetection(
            int classId, String className, double confidence, List<Double> boundingBox, double timestampSeconds) {}
}
