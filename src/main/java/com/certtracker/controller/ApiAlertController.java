package com.certtracker.controller;

import com.certtracker.entity.ApiAlert;
import com.certtracker.repository.ApiAlertRepository;

import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/api-alerts")
@CrossOrigin(origins = "*")
public class ApiAlertController {

    private final ApiAlertRepository alertRepository;

    public ApiAlertController(ApiAlertRepository alertRepository) {
        this.alertRepository = alertRepository;
    }

    @GetMapping
    public List<ApiAlert> getAllAlerts() {
        return alertRepository.findAllByOrderByCreatedAtDesc();
    }

    @GetMapping("/{id}")
    public ApiAlert getAlertById(@PathVariable Long id) {
        return alertRepository.findById(id)
                .orElseThrow(()
                        -> new RuntimeException("Alert not found"));
    }

    @GetMapping("/api/{apiId}")
    public List<ApiAlert> getAlertsByApiId(
            @PathVariable Long apiId) {

        return alertRepository
                .findByApiIdOrderByCreatedAtDesc(apiId);
    }

    @PutMapping("/{id}/acknowledge")
    public ApiAlert acknowledgeAlert(@PathVariable Long id) {

        ApiAlert alert = alertRepository.findById(id)
                .orElseThrow(()
                        -> new RuntimeException("Alert not found"));

        alert.setAcknowledged(true);
        alert.setAcknowledgedAt(LocalDateTime.now());

        return alertRepository.save(alert);
    }
}
