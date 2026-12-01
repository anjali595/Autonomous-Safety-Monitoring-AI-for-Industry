package com.industrialguard.repository;

import com.industrialguard.entity.IndustrialSite;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IndustrialSiteRepository extends JpaRepository<IndustrialSite, String> {
    List<IndustrialSite> findAllByOrderByNameAsc();
    boolean existsByNameIgnoreCase(String name);
}
