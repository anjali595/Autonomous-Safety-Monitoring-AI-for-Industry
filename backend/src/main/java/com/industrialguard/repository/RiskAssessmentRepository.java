package com.industrialguard.repository;

import com.industrialguard.entity.RiskAssessment;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RiskAssessmentRepository extends JpaRepository<RiskAssessment, String> {
    Optional<RiskAssessment> findFirstByOrderByAssessedAtDesc();
    Optional<RiskAssessment> findFirstBySiteIdOrderByAssessedAtDesc(String siteId);
    List<RiskAssessment> findByAssessedAtAfterOrderByAssessedAtAsc(Instant since);
    List<RiskAssessment> findBySiteIdAndAssessedAtAfterOrderByAssessedAtAsc(String siteId, Instant since);
}
