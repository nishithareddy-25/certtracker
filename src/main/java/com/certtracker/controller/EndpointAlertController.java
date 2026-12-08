package com.certtracker.controller;

import com.certtracker.entity.EndpointAlert;
import com.certtracker.repository.EndpointAlertRepository;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/endpoint-alerts")
@CrossOrigin("*")
public class EndpointAlertController {

    private final EndpointAlertRepository repository;

    public EndpointAlertController(EndpointAlertRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<EndpointAlert> getAllAlerts() {
        return repository.findAllByOrderByCreatedAtDesc();
    }

    @GetMapping("/{id}")
    public EndpointAlert getAlertById(@PathVariable Long id) {
        return repository.findById(id)
                .orElseThrow(()
                        -> new RuntimeException("Endpoint alert not found"));
    }

    @PutMapping("/{id}/acknowledge")
    public EndpointAlert acknowledgeAlert(@PathVariable Long id) {
        EndpointAlert alert = repository.findById(id)
                .orElseThrow(()
                        -> new RuntimeException("Endpoint alert not found"));

        alert.setAcknowledged(true);
        alert.setAcknowledgedAt(LocalDateTime.now());

        return repository.save(alert);
    }
}
