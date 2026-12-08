package com.certtracker.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.certtracker.entity.Settings;
import com.certtracker.repository.SettingsRepository;

@Service
public class SettingsService {

    private final SettingsRepository repository;

    public SettingsService(SettingsRepository repository) {
        this.repository = repository;
    }

    public Settings save(Settings settings) {
        return repository.save(settings);
    }

    public List<Settings> getAllSettings() {
        return repository.findAll();
    }
}
