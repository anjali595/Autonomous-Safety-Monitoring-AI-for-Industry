package com.industrialguard.repository;

import com.industrialguard.entity.SafetyOfficer;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SafetyOfficerRepository extends JpaRepository<SafetyOfficer, String> {
    List<SafetyOfficer> findAllByOrderByEscalationOrderAscNameAsc();
    List<SafetyOfficer> findByEnabledTrueOrderByEscalationOrderAscNameAsc();
}
