package com.certtracker.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.certtracker.entity.NetworkAlert;

@Repository
public interface NetworkAlertRepository
        extends JpaRepository<NetworkAlert, Long> {
}
