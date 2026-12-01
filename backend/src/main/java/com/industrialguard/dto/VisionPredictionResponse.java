package com.industrialguard.dto;

import java.util.List;

public record VisionPredictionResponse(
        String cameraId,
        String zone,
        String siteId,
        String mediaType,
        double durationSeconds,
        int sampledFrames,
        int detectionCount,
        List<Detection> detections) {
    public VisionPredictionResponse(
            String cameraId, String zone, String siteId, int detectionCount, List<Detection> detections) {
        this(cameraId, zone, siteId, "image", 0, 1, detectionCount, detections);
    }

    public record Detection(
            int classId,
            String className,
            double confidence,
            List<Double> boundingBox,
            boolean violation,
            String eventId,
            double timestampSeconds) {
        public Detection(
                int classId, String className, double confidence, List<Double> boundingBox,
                boolean violation, String eventId) {
            this(classId, className, confidence, boundingBox, violation, eventId, 0);
        }
    }
}
