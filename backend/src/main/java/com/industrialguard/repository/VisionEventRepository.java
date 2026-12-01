package com.industrialguard.repository;

import com.industrialguard.entity.VisionEvent;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VisionEventRepository extends JpaRepository<VisionEvent, String> {
    List<VisionEvent> findTop100ByOrderByOccurredAtDesc();
    List<VisionEvent> findTop100BySiteIdOrderByOccurredAtDesc(String siteId);
    List<VisionEvent> findBySiteIdAndOccurredAtBetweenOrderByOccurredAtAsc(String siteId, Instant from, Instant to);
    long countBySiteIdAndOccurredAtAfter(String siteId, Instant since);
    long countByOccurredAtAfter(Instant since);
    long countByViolationTrueAndOccurredAtAfter(Instant since);
}
