package com.certtracker.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.certtracker.entity.NetworkDevice;

@Repository
public interface NetworkDeviceRepository
        extends JpaRepository<NetworkDevice, Long> {
}
