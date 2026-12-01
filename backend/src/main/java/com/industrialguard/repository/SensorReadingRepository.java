package com.industrialguard.repository;

import com.industrialguard.entity.SensorReading;
import com.industrialguard.model.SensorType;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SensorReadingRepository extends JpaRepository<SensorReading, String> {
    List<SensorReading> findTop72ByTypeOrderByRecordedAtDesc(SensorType type);
    List<SensorReading> findTop72BySiteIdAndTypeOrderByRecordedAtDesc(String siteId, SensorType type);
    List<SensorReading> findAllByOrderByRecordedAtDesc();
    List<SensorReading> findAllBySiteIdOrderByRecordedAtDesc(String siteId);
    List<SensorReading> findByTypeAndRecordedAtBetweenOrderByRecordedAtAsc(
            SensorType type, Instant from, Instant to);
    List<SensorReading> findBySiteIdAndTypeAndRecordedAtBetweenOrderByRecordedAtAsc(
            String siteId, SensorType type, Instant from, Instant to);
    List<SensorReading> findByRecordedAtBetweenOrderByRecordedAtAsc(Instant from, Instant to);
    List<SensorReading> findBySiteIdAndRecordedAtBetweenOrderByRecordedAtAsc(
            String siteId, Instant from, Instant to);
    long countByRecordedAtAfter(Instant since);
}
