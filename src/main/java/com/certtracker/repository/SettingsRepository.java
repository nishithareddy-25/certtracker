package com.certtracker.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.certtracker.entity.Settings;

@Repository
public interface SettingsRepository
        extends JpaRepository<Settings, Long> {

}
