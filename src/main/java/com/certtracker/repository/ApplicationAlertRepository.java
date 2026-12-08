package com.certtracker.repository;

import com.certtracker.entity.ApplicationAlert;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ApplicationAlertRepository
        extends JpaRepository<ApplicationAlert, Long> {

    List<ApplicationAlert> findAllByOrderByCreatedAtDesc();

    List<ApplicationAlert> findByApplicationIdOrderByCreatedAtDesc(Long applicationId);
}
