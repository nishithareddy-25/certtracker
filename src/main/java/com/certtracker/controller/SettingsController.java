package com.certtracker.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.CrossOrigin;

import com.certtracker.entity.Settings;
import com.certtracker.service.SettingsService;

@RestController
@CrossOrigin(origins = "*")
public class SettingsController {

    private final SettingsService service;

    public SettingsController(SettingsService service) {
        this.service = service;
    }

    @PostMapping("/settings")
    public Settings saveSettings(@RequestBody Settings settings) {
        return service.save(settings);
    }

    @GetMapping("/settings")
    public List<Settings> getAllSettings() {
        return service.getAllSettings();
    }
}
