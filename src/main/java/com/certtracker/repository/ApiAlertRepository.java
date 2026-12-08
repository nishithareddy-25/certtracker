package com.certtracker.repository;

import com.certtracker.entity.ApiAlert;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ApiAlertRepository
        extends JpaRepository<ApiAlert, Long> {

    List<ApiAlert> findAllByOrderByCreatedAtDesc();

    List<ApiAlert> findByApiIdOrderByCreatedAtDesc(Long apiId);
}
