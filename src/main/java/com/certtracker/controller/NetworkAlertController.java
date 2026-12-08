package com.certtracker.controller;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.certtracker.entity.NetworkAlert;
import com.certtracker.repository.NetworkAlertRepository;

@RestController
@RequestMapping("/network-alerts")
@CrossOrigin("*")
public class NetworkAlertController {

    private final NetworkAlertRepository repository;

    public NetworkAlertController(NetworkAlertRepository repository) {
        this.repository = repository;
    }

    // Get all network alerts
    @GetMapping
    public List<NetworkAlert> getAllAlerts() {
        return repository.findAll();
    }

    // Get alert by ID
    @GetMapping("/{id}")
    public NetworkAlert getAlertById(@PathVariable Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Alert not found"));
    }

    // Acknowledge network alert
    @PutMapping("/{id}/acknowledge")
    public NetworkAlert acknowledgeAlert(@PathVariable Long id) {

        NetworkAlert alert = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Alert not found"));

        alert.setAcknowledged(true);
        alert.setAcknowledgedAt(LocalDateTime.now());

        return repository.save(alert);
    }

    // Mark single alert as READ
    @PutMapping("/{id}/read")
    public ResponseEntity<?> markAlertAsRead(@PathVariable Long id) {

        return repository.findById(id).map(alert -> {
            alert.setRead(true);
            repository.save(alert);
            return ResponseEntity.ok().build();
        }).orElse(ResponseEntity.notFound().build());
    }

    // Mark all network alerts as READ
    @PutMapping("/read-all")
    public ResponseEntity<?> markAllAlertsAsRead() {

        List<NetworkAlert> alerts = repository.findAll();

        for (NetworkAlert alert : alerts) {
            alert.setRead(true);
        }

        repository.saveAll(alerts);

        return ResponseEntity.ok().build();
    }
}
