package com.certtracker.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.*;

import com.certtracker.entity.MonitoredApi;
import com.certtracker.repository.MonitoredApiRepository;

@RestController
@RequestMapping("/api/monitoring/api")
@CrossOrigin(origins = "*")
public class ApiSummaryController {

    private final MonitoredApiRepository repository;

    public ApiSummaryController(MonitoredApiRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/summary")
    public Map<String, Object> getSummary() {

        List<MonitoredApi> list = repository.findAll();

        int healthy = 0, warning = 0, critical = 0, unknown = 0;

        for (MonitoredApi item : list) {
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
        result.put("totalApis", list.size());
        result.put("healthy", healthy);
        result.put("warning", warning);
        result.put("critical", critical);
        result.put("unknown", unknown);

        return result;
    }
}
