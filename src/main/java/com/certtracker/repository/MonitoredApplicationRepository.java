package com.certtracker.repository;

import com.certtracker.entity.MonitoredApplication;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MonitoredApplicationRepository
        extends JpaRepository<MonitoredApplication, Long> {

    boolean existsByApplicationUrlIgnoreCaseAndEnvironmentIgnoreCase(
            String applicationUrl,
            String environment
    );

    boolean existsByApplicationUrlIgnoreCaseAndEnvironmentIgnoreCaseAndIdNot(
            String applicationUrl,
            String environment,
            Long id
    );
}
