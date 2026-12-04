package com.industrialguard.repository;

import com.industrialguard.entity.EmergencyContact;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmergencyContactRepository extends JpaRepository<EmergencyContact, String> {
    List<EmergencyContact> findAllByOrderByCategoryAscNameAsc();
}
