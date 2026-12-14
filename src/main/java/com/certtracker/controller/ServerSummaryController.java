package com.certtracker.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.CrossOrigin;

import com.certtracker.entity.ServerMetric;
import com.certtracker.repository.ServerMetricRepository;
import com.certtracker.service.ServerMonitoringService;

@RestController
@RequestMapping("/api/monitoring/server")
@CrossOrigin(origins = "*")
public class ServerSummaryController {

    private final ServerMetricRepository serverMetricRepository;
    private final ServerMonitoringService serverMonitoringService;

    public ServerSummaryController(
            ServerMetricRepository serverMetricRepository,
            ServerMonitoringService serverMonitoringService) {
        this.serverMetricRepository = serverMetricRepository;
        this.serverMonitoringService = serverMonitoringService;
    }

    @GetMapping("/summary")
    public Map<String, Object> getServerSummary() {

        List<ServerMetric> servers = serverMetricRepository.findAll();

        int healthy = 0;
        int warning = 0;
        int critical = 0;
        int unknown = 0;

        for (ServerMetric server : servers) {

            String status = server.getStatus();

            if (status == null) {
                unknown++;
                continue;
            }

            status = status.toUpperCase();

            if (status.equals("NORMAL")
                    || status.equals("UP")
                    || status.equals("HEALTHY")) {
                healthy++;

            } else if (status.equals("WARNING")) {
                warning++;

            } else if (status.equals("CRITICAL")
                    || status.equals("DOWN")
                    || status.equals("OFFLINE")) {
                critical++;
            } else {
                unknown++;
            }
        }

        Map<String, Object> result = new HashMap<>();

        result.put("totalServers", servers.size());
        result.put("healthy", healthy);
        result.put("warning", warning);
        result.put("critical", critical);
        result.put("unknown", unknown);

        return result;
    }

    @GetMapping("/metrics")
    public List<ServerMetric> getServerMetrics() {
        return serverMonitoringService.getAllMetrics();
    }
}
