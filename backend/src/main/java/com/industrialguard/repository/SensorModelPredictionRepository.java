package com.industrialguard.repository;

import com.industrialguard.entity.SensorModelPrediction;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SensorModelPredictionRepository extends JpaRepository<SensorModelPrediction, String> {
    List<SensorModelPrediction> findTop100BySiteIdOrderByPredictedAtDesc(String siteId);
    List<SensorModelPrediction> findTop100ByPredictedAtAfterOrderByPredictedAtDesc(Instant since);
}
