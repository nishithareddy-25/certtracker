package com.certtracker.repository;

import com.certtracker.entity.ServerMetric;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServerMetricRepository
        extends JpaRepository<ServerMetric, Long> {
}
