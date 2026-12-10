package com.certtracker.controller;

import com.certtracker.entity.ServerMetricHistory;
import com.certtracker.service.ServerMonitoringService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/metrics")
@CrossOrigin(origins = "*")
public class MetricsHistoryController {

    private final ServerMonitoringService serverMonitoringService;

    public MetricsHistoryController(ServerMonitoringService serverMonitoringService) {
        this.serverMonitoringService = serverMonitoringService;
    }

    @GetMapping("/history/{instanceId}")
    public ResponseEntity<List<ServerMetricHistory>> getMetricHistory(
            @PathVariable String instanceId,
            @RequestParam(required = false) String metric,
            @RequestParam(defaultValue = "3600") long sinceSeconds) {

        Instant since = Instant.now().minusSeconds(sinceSeconds);
        List<ServerMetricHistory> history;

        if (metric != null && !metric.isBlank()) {
            history = serverMonitoringService.getMetricHistory(instanceId, metric, since);
        } else {
            history = serverMonitoringService.getAllMetricHistory(instanceId, since);
        }

        return ResponseEntity.ok(history);
    }

    @GetMapping("/history/{instanceId}/summary")
    public ResponseEntity<Map<String, Object>> getMetricHistorySummary(
            @PathVariable String instanceId,
            @RequestParam(defaultValue = "3600") long sinceSeconds) {

        Instant since = Instant.now().minusSeconds(sinceSeconds);
        List<ServerMetricHistory> history = serverMonitoringService.getAllMetricHistory(instanceId, since);

        // Group by metric name and compute stats
        Map<String, List<ServerMetricHistory>> byMetric = history.stream()
                .collect(java.util.stream.Collectors.groupingBy(ServerMetricHistory::getMetricName));

        Map<String, Object> summary = new java.util.LinkedHashMap<>();
        for (Map.Entry<String, List<ServerMetricHistory>> entry : byMetric.entrySet()) {
            List<Double> values = entry.getValue().stream()
                    .map(ServerMetricHistory::getValue)
                    .filter(v -> v != null)
                    .toList();

            if (!values.isEmpty()) {
                double min = values.stream().min(Double::compare).orElse(0.0);
                double max = values.stream().max(Double::compare).orElse(0.0);
                double avg = values.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
                double latest = values.get(values.size() - 1);

                summary.put(entry.getKey(), Map.of(
                        "min", min,
                        "max", max,
                        "avg", avg,
                        "latest", latest,
                        "count", values.size()
                ));
            }
        }

        return ResponseEntity.ok(summary);
    }
}