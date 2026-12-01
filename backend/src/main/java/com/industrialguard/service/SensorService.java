package com.industrialguard.service;

import com.industrialguard.dto.SensorReadingRequest;
import com.industrialguard.dto.SensorReadingResponse;
import com.industrialguard.dto.SensorStatusResponse;
import com.industrialguard.entity.SensorReading;
import com.industrialguard.exception.NotFoundException;
import com.industrialguard.model.SensorType;
import com.industrialguard.model.DataSource;
import com.industrialguard.repository.SensorReadingRepository;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SensorService {
    private static final DateTimeFormatter LABEL_FORMAT = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneOffset.UTC);
    private final SensorReadingRepository readings;
    private final RiskService riskService;
    private final AlertService alertService;

    public SensorService(SensorReadingRepository readings, RiskService riskService, AlertService alertService) {
        this.readings = readings;
        this.riskService = riskService;
        this.alertService = alertService;
    }

    @Transactional
    public SensorReadingResponse ingest(SensorReadingRequest request) {
        validate(request);
        SensorReadingRequest liveRequest = new SensorReadingRequest(
                request.type(), request.value(), request.siteId(), request.zone(), request.recordedAt(), DataSource.LIVE);
        SensorReading saved = readings.save(toEntity(liveRequest));
        alertService.createSensorAlertIfNeeded(saved);
        riskService.recalculate(saved.getSiteId());
        return response(saved);
    }

    @Transactional
    public List<SensorReadingResponse> ingestDemo(List<SensorReadingRequest> requests) {
        if (requests.isEmpty()) throw new IllegalArgumentException("At least one sensor reading is required");
        if (requests.size() > 500) throw new IllegalArgumentException("A maximum of 500 readings can be imported at once");
        requests.forEach(this::validate);

        List<SensorReading> saved = readings.saveAll(requests.stream()
                .map(request -> new SensorReadingRequest(
                        request.type(), request.value(), request.siteId(), request.zone(),
                        request.recordedAt(), DataSource.DEMO))
                .map(this::toEntity)
                .toList());
        saved.forEach(alertService::createSensorAlertIfNeeded);
        saved.stream().map(SensorReading::getSiteId).distinct().forEach(riskService::recalculate);
        return saved.stream().map(this::response).toList();
    }

    @Transactional(readOnly = true)
    public List<SensorReadingResponse> history(SensorType type, Instant from, Instant to, String siteId) {
        validateRange(from, to);
        List<SensorReading> result;
        if (from != null && to != null) {
            result = siteId == null
                    ? (type == null
                            ? readings.findByRecordedAtBetweenOrderByRecordedAtAsc(from, to)
                            : readings.findByTypeAndRecordedAtBetweenOrderByRecordedAtAsc(type, from, to))
                    : (type == null
                            ? readings.findBySiteIdAndRecordedAtBetweenOrderByRecordedAtAsc(siteId, from, to)
                            : readings.findBySiteIdAndTypeAndRecordedAtBetweenOrderByRecordedAtAsc(
                                    siteId, type, from, to));
        } else {
            result = siteId == null
                    ? (type == null
                            ? readings.findAllByOrderByRecordedAtDesc()
                            : readings.findTop72ByTypeOrderByRecordedAtDesc(type))
                    : (type == null
                            ? readings.findAllBySiteIdOrderByRecordedAtDesc(siteId)
                            : readings.findTop72BySiteIdAndTypeOrderByRecordedAtDesc(siteId, type));
        }
        return result.stream().map(this::response).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, SensorStatusResponse> latest(String siteId) {
        Map<String, SensorStatusResponse> latest = new LinkedHashMap<>();
        for (SensorType type : SensorType.values()) {
            List<SensorReading> records = siteId == null
                    ? readings.findTop72ByTypeOrderByRecordedAtDesc(type)
                    : readings.findTop72BySiteIdAndTypeOrderByRecordedAtDesc(siteId, type);
            if (records.isEmpty()) continue;
            SensorReading current = records.get(0);
            List<SensorStatusResponse.HistoryPoint> points = records.stream()
                    .sorted(Comparator.comparing(SensorReading::getRecordedAt))
                    .map(record -> new SensorStatusResponse.HistoryPoint(
                            LABEL_FORMAT.format(record.getRecordedAt()), record.getValue(), record.getRecordedAt()))
                    .toList();
            latest.put(type.name(), new SensorStatusResponse(
                    current.getValue(), SensorRules.severity(type, current.getValue()).name(),
                    current.getDataSource() == DataSource.LIVE
                            && current.getRecordedAt().isAfter(Instant.now().minusSeconds(300)),
                    current.getRecordedAt(), current.getDataSource(), points));
        }
        return latest;
    }

    @Transactional(readOnly = true)
    public SensorReading require(String id) {
        return readings.findById(id).orElseThrow(() -> new NotFoundException("Sensor reading not found: " + id));
    }

    private void validateRange(Instant from, Instant to) {
        if ((from == null) != (to == null)) throw new IllegalArgumentException("Both from and to are required together");
        if (from != null && from.isAfter(to)) throw new IllegalArgumentException("from must not be later than to");
    }

    private SensorReadingResponse response(SensorReading reading) {
        return new SensorReadingResponse(reading.getId(), reading.getType(), reading.getValue(), reading.getUnit(),
                reading.getZone(), reading.getSiteId(), reading.getRecordedAt(), reading.getDataSource());
    }

    private void validate(SensorReadingRequest request) {
        if (request.type() == null || request.value() == null
                || request.siteId() == null || request.siteId().isBlank()
                || request.zone() == null || request.zone().isBlank()) {
            throw new IllegalArgumentException("type, value, siteId, and zone are required");
        }
        SensorRules.validateValue(request.type(), request.value());
        Instant at = request.recordedAt() == null ? Instant.now() : request.recordedAt();
        if (at.isAfter(Instant.now().plusSeconds(60))) {
            throw new IllegalArgumentException("recordedAt cannot be in the future");
        }
    }

    private SensorReading toEntity(SensorReadingRequest request) {
        return new SensorReading(
                request.type(), request.value(), SensorRules.unit(request.type()),
                request.zone().trim(), request.siteId().trim(),
                request.recordedAt() == null ? Instant.now() : request.recordedAt(),
                request.dataSource() == null ? DataSource.LIVE : request.dataSource());
    }
}
