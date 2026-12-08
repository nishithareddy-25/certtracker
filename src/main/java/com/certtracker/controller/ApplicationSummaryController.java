package com.certtracker.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.*;

import com.certtracker.entity.MonitoredApplication;
import com.certtracker.repository.MonitoredApplicationRepository;

@RestController
@RequestMapping("/api/monitoring/applications")
@CrossOrigin(origins = "*")
public class ApplicationSummaryController {

    private final MonitoredApplicationRepository repository;

    public ApplicationSummaryController(
            MonitoredApplicationRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/summary")
    public Map<String, Object> getSummary() {

        List<MonitoredApplication> list = repository.findAll();

        int healthy = 0, warning = 0, critical = 0, unknown = 0;

        for (MonitoredApplication item : list) {
            String status = item.getStatus();

            if (status == null) {
                unknown++;
            } else if (status.equalsIgnoreCase("UP")) {
                healthy++;
            } else if (status.equalsIgnoreCase("WARNING")) {
                warning++;
            } else if (status.equalsIgnoreCase("DOWN")) {
                critical++;
            } else {
                unknown++;
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("totalApplications", list.size());
        result.put("healthy", healthy);
        result.put("warning", warning);
        result.put("critical", critical);
        result.put("unknown", unknown);

        return result;
    }
}
