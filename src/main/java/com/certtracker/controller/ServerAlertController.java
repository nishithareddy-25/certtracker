package com.certtracker.controller;

import com.certtracker.entity.ServerAlert;
import com.certtracker.repository.ServerAlertRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/server-alerts")
@CrossOrigin(origins = "*")
public class ServerAlertController {

    @Autowired
    private ServerAlertRepository serverAlertRepository;

    // 1. Get all server alerts (newest first)
    @GetMapping
    public List<ServerAlert> getAllServerAlerts() {
        return serverAlertRepository.findAllByOrderByCreatedAtDesc();
    }

    // 2. Get alerts for a specific server
    @GetMapping("/server/{serverId}")
    public List<ServerAlert> getAlertsByServer(@PathVariable Long serverId) {
        return serverAlertRepository.findByServerIdOrderByCreatedAtDesc(serverId);
    }

    // 3. Get unread & unacknowledged alert count
    @GetMapping("/stats")
    public Map<String, Long> getAlertStats() {
        List<ServerAlert> all = serverAlertRepository.findAll();
        long unread = all.stream().filter(a -> !a.isRead()).count();
        long active = all.stream().filter(a -> !a.isAcknowledged()).count();
        long critical = all.stream().filter(a -> !a.isAcknowledged() && "CRITICAL".equalsIgnoreCase(a.getSeverity())).count();
        return Map.of(
                "total", (long) all.size(),
                "unread", unread,
                "active", active,
                "critical", critical
        );
    }

    // 4. Mark single alert as read
    @PutMapping("/{id}/read")
    public ResponseEntity<ServerAlert> markAsRead(@PathVariable Long id) {
        return serverAlertRepository.findById(id).map(alert -> {
            alert.setRead(true);
            return ResponseEntity.ok(serverAlertRepository.save(alert));
        }).orElse(ResponseEntity.notFound().build());
    }

    // 5. Acknowledge single alert
    @PutMapping("/{id}/acknowledge")
    public ResponseEntity<ServerAlert> acknowledgeAlert(@PathVariable Long id) {
        return serverAlertRepository.findById(id).map(alert -> {
            alert.setAcknowledged(true);
            alert.setRead(true);
            alert.setAcknowledgedAt(LocalDateTime.now());
            return ResponseEntity.ok(serverAlertRepository.save(alert));
        }).orElse(ResponseEntity.notFound().build());
    }

    // 6. Acknowledge all active server alerts
    @PutMapping("/acknowledge-all")
    public ResponseEntity<?> acknowledgeAllAlerts() {
        List<ServerAlert> alerts = serverAlertRepository.findAll();
        LocalDateTime now = LocalDateTime.now();
        for (ServerAlert alert : alerts) {
            if (!alert.isAcknowledged()) {
                alert.setAcknowledged(true);
                alert.setRead(true);
                alert.setAcknowledgedAt(now);
            }
        }
        serverAlertRepository.saveAll(alerts);
        return ResponseEntity.ok(Map.of("message", "All server alerts acknowledged"));
    }

    // 7. Delete an alert
    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteAlert(@PathVariable Long id) {
        if (!serverAlertRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        serverAlertRepository.deleteById(id);
        return ResponseEntity.ok(Map.of("message", "Server alert deleted"));
    }
}
