package com.certtracker.repository;

import com.certtracker.entity.ServerMetric;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServerMetricRepository
        extends JpaRepository<ServerMetric, Long> {
    Optional<ServerMetric> findByInstanceIdIgnoreCase(String instanceId);
}
