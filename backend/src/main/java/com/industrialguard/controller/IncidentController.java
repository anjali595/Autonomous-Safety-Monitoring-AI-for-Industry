package com.industrialguard.controller;

import com.industrialguard.dto.*;
import com.industrialguard.model.IncidentStatus;
import com.industrialguard.model.Severity;
import com.industrialguard.service.IncidentService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/incidents")
public class IncidentController {
    private final IncidentService incidents;

    public IncidentController(IncidentService incidents) {
        this.incidents = incidents;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public IncidentResponse create(@Valid @RequestBody IncidentCreateRequest request) {
        return incidents.create(request);
    }

    @GetMapping
    public List<IncidentResponse> list(
            @RequestParam(name = "severity", required = false) Severity severity,
            @RequestParam(name = "status", required = false) IncidentStatus status,
            @RequestParam(name = "siteId", required = false) String siteId) {
        return incidents.list(severity, status, siteId);
    }

    @GetMapping("/{id}")
    public IncidentResponse get(
            @PathVariable("id") String id, @RequestParam(name = "siteId", required = false) String siteId) {
        return incidents.get(id, siteId);
    }

    @PatchMapping("/{id}/status")
    public IncidentResponse updateStatus(@PathVariable("id") String id, @Valid @RequestBody IncidentStatusRequest request) {
        return incidents.updateStatus(id, request.status());
    }

    @PatchMapping("/{id}/assign")
    public IncidentResponse assign(@PathVariable("id") String id, @Valid @RequestBody AssignIncidentRequest request) {
        return incidents.assign(id, request.assignedTo());
    }

    @PostMapping("/{id}/notes")
    public IncidentResponse addNote(@PathVariable("id") String id, @Valid @RequestBody IncidentNoteRequest request) {
        return incidents.addNote(id, request.author(), request.text());
    }

    @PatchMapping("/{id}/escalate")
    public IncidentResponse escalate(@PathVariable("id") String id) {
        return incidents.escalate(id);
    }
}
