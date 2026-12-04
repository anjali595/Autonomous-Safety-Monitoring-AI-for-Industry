package com.industrialguard.repository;

import com.industrialguard.entity.AlertConfiguration;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertConfigurationRepository extends JpaRepository<AlertConfiguration, String> {}
