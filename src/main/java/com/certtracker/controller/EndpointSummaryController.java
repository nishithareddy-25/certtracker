package com.certtracker.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.*;

import com.certtracker.entity.EndpointDevice;
import com.certtracker.repository.EndpointDeviceRepository;

@RestController
@RequestMapping("/api/monitoring/endpoint")
@CrossOrigin(origins = "*")
public class EndpointSummaryController {

    private final EndpointDeviceRepository repository;

    public EndpointSummaryController(EndpointDeviceRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/summary")
    public Map<String, Object> getSummary() {

        List<EndpointDevice> list = repository.findAll();

        int healthy = 0, warning = 0, critical = 0, unknown = 0;

        for (EndpointDevice item : list) {
            String status = item.getStatus();

            if (status == null) {
                unknown++;
            } else if (status.equalsIgnoreCase("NORMAL")
                    || status.equalsIgnoreCase("UP")
                    || status.equalsIgnoreCase("ONLINE")
                    || status.equalsIgnoreCase("HEALTHY")) {
                healthy++;
            } else if (status.equalsIgnoreCase("WARNING")) {
                warning++;
            } else if (status.equalsIgnoreCase("CRITICAL")
                    || status.equalsIgnoreCase("DOWN")
                    || status.equalsIgnoreCase("OFFLINE")) {
                critical++;
            } else {
                unknown++;
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("totalEndpoints", list.size());
        result.put("healthy", healthy);
        result.put("warning", warning);
        result.put("critical", critical);
        result.put("unknown", unknown);

        return result;
    }
}
