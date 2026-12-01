package com.industrialguard;

import static org.assertj.core.api.Assertions.assertThat;

import com.industrialguard.dto.SensorReadingRequest;
import com.industrialguard.model.SensorType;
import com.industrialguard.repository.SensorReadingRepository;
import com.industrialguard.service.AlertService;
import com.industrialguard.service.JsonService;
import com.industrialguard.service.RiskService;
import com.industrialguard.service.SensorService;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import({JsonService.class, SensorService.class, RiskService.class, AlertService.class})
class SensorServiceTest {
    @Autowired
    SensorReadingRepository sensorReadingRepository;

    @Autowired
    SensorService sensorService;

    @Test
    void shouldPersistAndReadSensorReadings() {
        SensorReadingRequest request = new SensorReadingRequest(
                SensorType.gas, 82.0, "plant-a", "Zone C — Chemical Storage", Instant.now());

        sensorService.ingest(request);

        assertThat(sensorReadingRepository.findAll()).hasSize(1);
        assertThat(sensorReadingRepository.findAll().get(0).getType()).isEqualTo(SensorType.gas);
        assertThat(sensorReadingRepository.findAll().get(0).getValue()).isEqualTo(82.0);
    }

    @Test
    void shouldRejectOutOfRangeSensorReading() {
        SensorReadingRequest request = new SensorReadingRequest(
                SensorType.humidity, 120.0, "plant-a", "Zone A — Assembly Line", Instant.now());

        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> sensorService.ingest(request));
    }
}
