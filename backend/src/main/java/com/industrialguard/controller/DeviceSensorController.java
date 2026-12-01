package com.industrialguard.controller;

import com.industrialguard.dto.SensorReadingRequest;
import com.industrialguard.dto.SensorReadingResponse;
import com.industrialguard.service.SensorDeviceCredentialService;
import com.industrialguard.service.SensorService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/device")
public class DeviceSensorController {
    private final SensorDeviceCredentialService credentials;
    private final SensorService sensors;

    public DeviceSensorController(SensorDeviceCredentialService credentials, SensorService sensors) {
        this.credentials = credentials;
        this.sensors = sensors;
    }

    @PostMapping("/readings")
    @ResponseStatus(HttpStatus.CREATED)
    public SensorReadingResponse ingest(
            @RequestHeader(name = "X-Device-Key", required = false) String deviceKey,
            @Valid @RequestBody SensorReadingRequest request) {
        credentials.authorize(request.siteId(), deviceKey);
        return sensors.ingest(request);
    }
}
