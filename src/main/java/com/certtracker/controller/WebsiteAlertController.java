package com.certtracker.controller;

import com.certtracker.entity.WebsiteAlert;
import com.certtracker.repository.WebsiteAlertRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/website-alerts")
@CrossOrigin(origins = "*")
public class WebsiteAlertController {

    @Autowired
    private WebsiteAlertRepository alertRepository;

    // Get all website alerts
    @GetMapping
    public List<WebsiteAlert> getAllAlerts() {
        return alertRepository.findAll();
    }

    // Get alert by ID
    @GetMapping("/{id}")
    public WebsiteAlert getAlertById(@PathVariable Long id) {
        return alertRepository.findById(id)
                .orElseThrow(()
                        -> new RuntimeException("Website alert not found"));
    }

    // Mark single website alert as READ
    @PutMapping("/{id}/read")
    public ResponseEntity<?> markAlertAsRead(@PathVariable Long id) {

        return alertRepository.findById(id).map(alert -> {
            alert.setRead(true);
            alertRepository.save(alert);
            return ResponseEntity.ok().build();
        }).orElse(ResponseEntity.notFound().build());
    }

    // Mark all website alerts as READ
    @PutMapping("/read-all")
    public ResponseEntity<?> markAllAlertsAsRead() {

        List<WebsiteAlert> alerts = alertRepository.findAll();

        for (WebsiteAlert alert : alerts) {
            alert.setRead(true);
        }

        alertRepository.saveAll(alerts);

        return ResponseEntity.ok().build();
    }
}
