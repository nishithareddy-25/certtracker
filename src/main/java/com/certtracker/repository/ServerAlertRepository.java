package com.certtracker.repository;

import com.certtracker.entity.ServerAlert;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ServerAlertRepository
        extends JpaRepository<ServerAlert, Long> {

    boolean existsByServerIdAndAlertTypeAndSeverityAndAcknowledgedFalse(
            Long serverId,
            String alertType,
            String severity
    );

    List<ServerAlert> findAllByOrderByCreatedAtDesc();

    List<ServerAlert> findByServerIdOrderByCreatedAtDesc(
            Long serverId
    );
}
