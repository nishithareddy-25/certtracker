package com.certtracker.controller;

import com.certtracker.entity.ApplicationAlert;
import com.certtracker.repository.ApplicationAlertRepository;

import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/application-alerts")
@CrossOrigin("*")
public class ApplicationAlertController {

    private final ApplicationAlertRepository repository;

    public ApplicationAlertController(
            ApplicationAlertRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<ApplicationAlert> getAllAlerts() {
        return repository.findAllByOrderByCreatedAtDesc();
    }

    @GetMapping("/{id}")
    public ApplicationAlert getAlert(@PathVariable Long id) {
        return repository.findById(id)
                .orElseThrow(()
                        -> new RuntimeException("Application alert not found"));
    }

    @GetMapping("/application/{applicationId}")
    public List<ApplicationAlert> getAlertsByApplication(
            @PathVariable Long applicationId) {
        return repository.findByApplicationIdOrderByCreatedAtDesc(
                applicationId);
    }

    @PutMapping("/{id}/acknowledge")
    public ApplicationAlert acknowledgeAlert(@PathVariable Long id) {

        ApplicationAlert alert = repository.findById(id)
                .orElseThrow(()
                        -> new RuntimeException("Application alert not found"));

        alert.setAcknowledged(true);
        alert.setAcknowledgedAt(LocalDateTime.now());

        return repository.save(alert);
    }
}
