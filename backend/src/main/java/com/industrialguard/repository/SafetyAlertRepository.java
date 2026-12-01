package com.industrialguard.repository;

import com.industrialguard.entity.SafetyAlert;
import com.industrialguard.model.AlertStatus;
import com.industrialguard.model.Severity;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SafetyAlertRepository extends JpaRepository<SafetyAlert, String> {
    List<SafetyAlert> findAllByOrderByCreatedAtDesc();
    List<SafetyAlert> findAllBySiteIdOrderByCreatedAtDesc(String siteId);
    List<SafetyAlert> findByStatusAndCreatedAtAfterOrderByCreatedAtDesc(AlertStatus status, Instant since);
    List<SafetyAlert> findBySeverityAndCreatedAtAfter(Severity severity, Instant since);
}
