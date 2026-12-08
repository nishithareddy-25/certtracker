package com.certtracker.controller;

import com.certtracker.entity.CertificateAlert;
import com.certtracker.repository.CertificateAlertRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/resources/alerts")
@CrossOrigin(origins = "*")
public class AlertAcknowledgementController {

    @Autowired
    private CertificateAlertRepository alertRepository;

    @PostMapping("/{id}/acknowledge")
    public String acknowledgeAlert(@PathVariable Long id) {

        CertificateAlert alert = alertRepository.findById(id)
                .orElseThrow(()
                        -> new RuntimeException("Alert not found"));

        alert.setAcknowledged(true);
        alert.setAcknowledgedAt(LocalDateTime.now());
        alert.setStatus("ACKNOWLEDGED");

        alertRepository.save(alert);

        return "Alert acknowledged successfully!";
    }
}
