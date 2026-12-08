package com.certtracker.repository;

import com.certtracker.entity.EndpointDevice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface EndpointDeviceRepository
        extends JpaRepository<EndpointDevice, Long> {

    boolean existsByHostnameIgnoreCase(String hostname);
}
