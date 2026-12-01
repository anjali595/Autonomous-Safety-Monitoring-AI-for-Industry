package com.industrialguard.controller;

import com.industrialguard.dto.VisionPredictionResponse;
import com.industrialguard.service.VisionInferenceService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.util.StringUtils;

@RestController
@RequestMapping("/api/v1/vision")
public class VisionPredictionController {
    private final VisionInferenceService inference;

    public VisionPredictionController(VisionInferenceService inference) {
        this.inference = inference;
    }

    @PostMapping(value = "/predictions", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public VisionPredictionResponse predict(
            @RequestParam(value = "image", required = false) MultipartFile image,
            @RequestParam(value = "video", required = false) MultipartFile video,
            @RequestParam("cameraId") String cameraId,
            @RequestParam("zone") String zone,
            @RequestParam("siteId") String siteId) {
        if (!StringUtils.hasText(cameraId) || !StringUtils.hasText(zone) || !StringUtils.hasText(siteId)) {
            throw new IllegalArgumentException("cameraId, zone, and siteId must not be blank");
        }
        MultipartFile file = image != null && !image.isEmpty() ? image : video;
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("An image or video file is required");
        if (image != null && !image.isEmpty() && video != null && !video.isEmpty()) {
            throw new IllegalArgumentException("Upload either one image or one video, not both");
        }
        return inference.predict(file, cameraId.trim(), zone.trim(), siteId.trim());
    }
}
