package com.industrialguard.controller;

import com.industrialguard.dto.VisionEventRequest;
import com.industrialguard.dto.VisionEventResponse;
import com.industrialguard.entity.VisionEvent;
import com.industrialguard.service.VisionEventService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/vision/events")
public class VisionController {
    private final VisionEventService events;

    public VisionController(VisionEventService events) {
        this.events = events;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VisionEventResponse ingest(@Valid @RequestBody VisionEventRequest request) {
        return response(events.ingest(request));
    }

    @PostMapping("/batch")
    @ResponseStatus(HttpStatus.CREATED)
    public List<VisionEventResponse> ingestBatch(
            @RequestBody @NotEmpty List<@NotNull @Valid VisionEventRequest> requests) {
        return events.ingestBatch(requests).stream().map(this::response).toList();
    }

    @GetMapping
    public List<VisionEventResponse> latest(@RequestParam(name = "siteId", required = false) String siteId) {
        return events.latest(siteId).stream().map(this::response).toList();
    }

    private VisionEventResponse response(VisionEvent event) {
        return new VisionEventResponse(event.getId(), event.getEventType(), event.getClassName(),
                event.getConfidence(), event.isViolation(), event.getCameraId(), event.getZone(),
                event.getSiteId(), event.getEvidenceRef(), event.getOccurredAt());
    }
}
