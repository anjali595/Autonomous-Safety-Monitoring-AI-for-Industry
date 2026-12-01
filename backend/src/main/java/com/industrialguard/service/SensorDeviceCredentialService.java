package com.industrialguard.service;

import com.industrialguard.repository.IndustrialSiteRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SensorDeviceCredentialService {
    private final Map<String, byte[]> siteKeys;
    private final IndustrialSiteRepository sites;

    public SensorDeviceCredentialService(
            @Value("${industrialguard.sensor.ingest-keys:}") String configuredKeys,
            IndustrialSiteRepository sites) {
        this.siteKeys = parseKeys(configuredKeys);
        this.sites = sites;
    }

    public void authorize(String siteId, String presentedKey) {
        byte[] expected = siteKeys.get(siteId);
        if (expected == null || presentedKey == null || presentedKey.isBlank()
                || !MessageDigest.isEqual(expected, presentedKey.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid sensor gateway credentials");
        }
        if (!sites.existsById(siteId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Sensor site not found");
        }
    }

    private Map<String, byte[]> parseKeys(String configuredKeys) {
        Map<String, byte[]> parsed = new HashMap<>();
        if (configuredKeys.isBlank()) return Map.of();

        for (String entry : configuredKeys.split(";")) {
            String[] pair = entry.split("=", 2);
            if (pair.length != 2 || pair[0].isBlank() || pair[1].isBlank()) {
                throw new IllegalStateException("SENSOR_INGEST_KEYS entries must use siteId=secret format");
            }
            if (parsed.putIfAbsent(pair[0].trim(), pair[1].trim().getBytes(StandardCharsets.UTF_8)) != null) {
                throw new IllegalStateException("SENSOR_INGEST_KEYS contains a duplicate site ID");
            }
        }
        return Map.copyOf(parsed);
    }
}
