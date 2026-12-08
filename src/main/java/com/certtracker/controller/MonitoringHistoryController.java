package com.certtracker.controller;

import java.util.List;

import org.springframework.web.bind.annotation.*;

import com.certtracker.entity.MonitoringHistory;
import com.certtracker.repository.MonitoringHistoryRepository;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class MonitoringHistoryController {

    private final MonitoringHistoryRepository repository;

    public MonitoringHistoryController(
            MonitoringHistoryRepository repository) {
        this.repository = repository;
    }

    // All monitoring history
    @GetMapping("/dashboard/response-history")
    public List<MonitoringHistory> getAllHistory() {
        return repository.findAllByOrderByRecordedAtDesc();
    }

    // Application history
    @GetMapping("/monitoring/applications/history")
    public List<MonitoringHistory> getApplicationHistory() {
        return repository.findByModuleOrderByRecordedAtDesc("APPLICATION");
    }

    // API history
    @GetMapping("/monitoring/api/history")
    public List<MonitoringHistory> getApiHistory() {
        return repository.findByModuleOrderByRecordedAtDesc("API");
    }
}
