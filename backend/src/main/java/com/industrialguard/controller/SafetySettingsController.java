package com.industrialguard.controller;

import com.industrialguard.dto.SafetySettingsResponse;
import com.industrialguard.dto.UpdateSafetySettingsRequest;
import com.industrialguard.service.SafetySettingsService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/v1/safety-settings", produces = MediaType.APPLICATION_JSON_VALUE)
public class SafetySettingsController {
    private final SafetySettingsService settings;

    public SafetySettingsController(SafetySettingsService settings) {
        this.settings = settings;
    }

    @GetMapping
    public SafetySettingsResponse get() {
        return settings.get();
    }

    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public SafetySettingsResponse update(@Valid @RequestBody UpdateSafetySettingsRequest request) {
        return settings.update(request);
    }
}
