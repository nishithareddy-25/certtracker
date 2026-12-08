package com.certtracker.repository;

import com.certtracker.entity.WebsiteAlert;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

@Repository
public interface WebsiteAlertRepository
        extends JpaRepository<WebsiteAlert, Long> {

    boolean existsByWebsiteIdAndAlertTypeAndUrlAndCreatedAtAfter(
            Long websiteId,
            String alertType,
            String url,
            LocalDateTime createdAt
    );
}
