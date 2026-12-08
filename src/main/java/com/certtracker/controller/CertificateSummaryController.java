package com.certtracker.controller;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.certtracker.entity.Certificate;
import com.certtracker.certtracker.repository.UniversalCertificateRepository;

@RestController
@RequestMapping("/api/monitoring/ssl")
@CrossOrigin(origins = "*")
public class CertificateSummaryController {

    private final UniversalCertificateRepository repository;

    public CertificateSummaryController(
            UniversalCertificateRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/summary")
    public Map<String, Object> getCertificateSummary() {

        List<Certificate> certificates = repository.findAll();

        int total = certificates.size();
        int valid = 0;
        int critical = 0;
        int warning = 0;
        int unknown = 0;

        LocalDate today = LocalDate.now();

        for (Certificate certificate : certificates) {

            String expiry = certificate.getExpiryDate();

            if (expiry == null || expiry.isBlank()) {
                unknown++;
                continue;
            }

            try {
                LocalDate expiryDate = LocalDate.parse(expiry);
                long days = ChronoUnit.DAYS.between(today, expiryDate);

                if (days < 0) {
                    critical++;
                } else if (days <= 30) {
                    warning++;
                } else {
                    valid++;
                }

            } catch (Exception e) {
                unknown++;
            }
        }

        Map<String, Object> result = new HashMap<>();

        result.put("totalCertificates", total);
        result.put("validCertificates", valid);
        result.put("critical", critical);
        result.put("warning", warning);
        result.put("healthy", valid);
        result.put("unknown", unknown);

        return result;
    }
}
