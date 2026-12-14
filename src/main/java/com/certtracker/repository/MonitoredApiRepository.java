package com.certtracker.repository;

import com.certtracker.entity.MonitoredApi;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MonitoredApiRepository
        extends JpaRepository<MonitoredApi, Long> {
    boolean existsByApiUrlIgnoreCase(String apiUrl);
}
