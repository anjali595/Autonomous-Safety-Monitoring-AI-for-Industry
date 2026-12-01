package com.industrialguard.repository;

import com.industrialguard.entity.SafetyIncident;
import com.industrialguard.model.IncidentStatus;
import com.industrialguard.model.Severity;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SafetyIncidentRepository extends JpaRepository<SafetyIncident, String> {
    List<SafetyIncident> findAllByOrderByCreatedAtDesc();
    List<SafetyIncident> findAllBySiteIdOrderByCreatedAtDesc(String siteId);
    long countByStatusNot(IncidentStatus status);
    long countBySeverityAndCreatedAtAfter(Severity severity, Instant since);
    Optional<SafetyIncident> findByIncidentNumber(String incidentNumber);
    List<SafetyIncident> findBySeverityOrderByCreatedAtDesc(Severity severity);
}
