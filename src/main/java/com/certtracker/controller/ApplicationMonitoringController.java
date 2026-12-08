package com.certtracker.controller;

import com.certtracker.entity.MonitoredApplication;
import com.certtracker.service.ApplicationMonitoringService;

import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/applications")
@CrossOrigin("*")
public class ApplicationMonitoringController {

    private final ApplicationMonitoringService service;

    public ApplicationMonitoringController(
            ApplicationMonitoringService service) {
        this.service = service;
    }

    @GetMapping
    public List<MonitoredApplication> getAllApplications() {
        return service.getAllApplications();
    }

    @GetMapping("/{id}")
    public MonitoredApplication getApplication(@PathVariable Long id) {
        return service.getApplicationById(id);
    }

    @PostMapping
    public ResponseEntity<?> addApplication(
            @RequestBody MonitoredApplication application) {

        try {
            MonitoredApplication saved
                    = service.addApplication(application);

            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(saved);

        } catch (RuntimeException e) {

            if (e.getMessage() != null
                    && e.getMessage().contains("already exists")) {

                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(Map.of("error", e.getMessage()));
            }

            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Unable to add application"));
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> updateApplication(
            @PathVariable Long id,
            @RequestBody MonitoredApplication application) {

        try {
            return ResponseEntity.ok(
                    service.updateApplication(id, application));

        } catch (RuntimeException e) {

            if (e.getMessage() != null
                    && e.getMessage().contains("already exists")) {

                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(Map.of("error", e.getMessage()));
            }

            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Unable to update application"));
        }
    }

    @PostMapping("/{id}/check")
    public MonitoredApplication checkApplication(@PathVariable Long id) {
        return service.checkManually(id);
    }
}
