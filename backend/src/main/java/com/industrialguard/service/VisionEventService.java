package com.industrialguard.service;

import com.industrialguard.dto.VisionEventRequest;
import com.industrialguard.entity.VisionEvent;
import com.industrialguard.repository.VisionEventRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VisionEventService {
    private final VisionEventRepository events;
    private final AlertService alertService;
    private final RiskService riskService;

    public VisionEventService(VisionEventRepository events, AlertService alertService, RiskService riskService) {
        this.events = events;
        this.alertService = alertService;
        this.riskService = riskService;
    }

    @Transactional
    public VisionEvent ingest(VisionEventRequest request) {
        return ingestBatch(List.of(request)).get(0);
    }

    @Transactional
    public List<VisionEvent> ingestBatch(List<VisionEventRequest> requests) {
        if (requests.isEmpty()) return List.of();
        if (requests.size() > 1000) throw new IllegalArgumentException("A maximum of 1,000 vision detections can be imported at once");
        requests.forEach(this::validate);

        List<VisionEvent> saved = events.saveAll(requests.stream().map(this::toEntity).toList());
        saved.forEach(alertService::createVisionAlertIfNeeded);
        saved.stream().map(VisionEvent::getSiteId).distinct().forEach(riskService::recalculate);
        return new ArrayList<>(saved);
    }

    @Transactional(readOnly = true)
    public List<VisionEvent> latest(String siteId) {
        return siteId == null
                ? events.findTop100ByOrderByOccurredAtDesc()
                : events.findTop100BySiteIdOrderByOccurredAtDesc(siteId);
    }

    private void validate(VisionEventRequest request) {
        if (request.eventType() == null || request.eventType().isBlank()
                || request.className() == null || request.className().isBlank()
                || request.confidence() == null || !Double.isFinite(request.confidence())
                || request.confidence() < 0 || request.confidence() > 1
                || request.cameraId() == null || request.cameraId().isBlank()
                || request.zone() == null || request.zone().isBlank()
                || request.siteId() == null || request.siteId().isBlank()) {
            throw new IllegalArgumentException("Vision detection details are invalid");
        }
        if (request.occurredAt() != null && request.occurredAt().isAfter(Instant.now().plusSeconds(60))) {
            throw new IllegalArgumentException("occurredAt cannot be in the future");
        }
    }

    private VisionEvent toEntity(VisionEventRequest request) {
        return new VisionEvent(request.eventType().trim(), request.className().trim(),
                request.confidence(), request.violation(), request.cameraId().trim(), request.zone().trim(),
                request.siteId().trim(), request.evidenceRef(),
                request.occurredAt() == null ? Instant.now() : request.occurredAt());
    }
}
