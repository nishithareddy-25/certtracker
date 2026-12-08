package com.certtracker.repository;

import com.certtracker.entity.EndpointAlert;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EndpointAlertRepository
        extends JpaRepository<EndpointAlert, Long> {

    List<EndpointAlert> findAllByOrderByCreatedAtDesc();

    boolean existsByDeviceIdAndAlertTypeAndSeverityAndAcknowledgedFalse(
            Long deviceId, String alertType, String severity);
}
