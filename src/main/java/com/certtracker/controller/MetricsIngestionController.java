package com.certtracker.controller;

import com.certtracker.dto.MetricsIngestionRequest;
import com.certtracker.entity.ServerMetric;
import com.certtracker.service.ServerMonitoringService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1")
@CrossOrigin(origins = "*")
public class MetricsIngestionController {

    private final ServerMonitoringService serverMonitoringService;

    public MetricsIngestionController(ServerMonitoringService serverMonitoringService) {
        this.serverMonitoringService = serverMonitoringService;
    }

    @PostMapping("/metrics")
    public ResponseEntity<Map<String, Object>> ingestMetrics(@RequestBody Object incoming) {
        try {
            ServerMetric saved;
            if (incoming instanceof MetricsIngestionRequest) {
                saved = processMetricsRequest((MetricsIngestionRequest) incoming);
            } else if (incoming instanceof ServerMetric) {
                saved = serverMonitoringService.processAgentReport((ServerMetric) incoming);
            } else {
                // Try to parse as Map for flexible JSON handling
                @SuppressWarnings("unchecked")
                Map<String, Object> map = (Map<String, Object>) incoming;
                saved = processMetricsMap(map);
            }
            return ResponseEntity.ok(Map.of(
                    "status", "success",
                    "message", "Metrics ingested successfully",
                    "serverId", saved.getId(),
                    "serverName", saved.getServerName()
            ));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of(
                    "status", "error",
                    "message", "Failed to ingest metrics: " + e.getMessage()
            ));
        }
    }

    @PostMapping("/metrics/agent")
    public ResponseEntity<Map<String, Object>> ingestAgentMetrics(@RequestBody Object incoming) {
        return ingestMetrics(incoming);
    }

    private ServerMetric processMetricsRequest(MetricsIngestionRequest request) {
        String identifier = request.getIdentifier();
        if (identifier == null || identifier.isBlank()) {
            throw new IllegalArgumentException("assetId or hostname is required");
        }

        ServerMetric existing = serverMonitoringService.getAllMetrics().stream()
                .filter(s -> identifier.equalsIgnoreCase(s.getInstanceId()) ||
                        (request.getAssetId() != null && request.getAssetId().equalsIgnoreCase(s.getInstanceId())))
                .findFirst()
                .orElse(new ServerMetric());

        existing.setServerName(request.getHostname() != null ? request.getHostname() : identifier);
        existing.setInstanceId(identifier);
        existing.setRegion("REMOTE");
        existing.setServerType("AGENT");

        String metric = request.getMetric();
        Double value = request.getValue();
        if (metric != null && value != null) {
            switch (metric.toLowerCase()) {
                case "cpu_usage", "cpu" -> existing.setCpuUsage(value);
                case "mem_usage", "memory_usage", "memory", "ram" -> existing.setMemoryUsage(value);
                case "disk_usage", "disk", "storage" -> existing.setDiskUsage(value);
                case "network_in", "network_in_kb" -> existing.setNetworkInKB(value);
                case "network_out", "network_out_kb" -> existing.setNetworkOutKB(value);
                case "disk_read_ops" -> existing.setDiskReadOps(value.longValue());
                case "disk_write_ops" -> existing.setDiskWriteOps(value.longValue());
                case "latency_ms", "latency" -> existing.setLatencyMs(value);
                default -> {
                }
            }
        }

        existing.setLastChecked(java.time.LocalDateTime.now());
        serverMonitoringService.updateStatus(existing);
        ServerMetric saved = serverMonitoringService.saveMetrics(existing);
        return saved;
    }

    private ServerMetric processMetricsMap(Map<String, Object> map) {
        String assetId = (String) map.get("assetId");
        String hostname = (String) map.get("hostname");
        String metric = (String) map.get("metric");
        Object valueObj = map.get("value");
        Object tsObj = map.get("ts");

        String identifier = assetId != null ? assetId : hostname;
        if (identifier == null || identifier.isBlank()) {
            throw new IllegalArgumentException("assetId or hostname is required");
        }

        Double value = null;
        if (valueObj instanceof Number) {
            value = ((Number) valueObj).doubleValue();
        } else if (valueObj instanceof String) {
            try {
                value = Double.parseDouble((String) valueObj);
            } catch (NumberFormatException ignored) {
            }
        }

        ServerMetric existing = serverMonitoringService.getAllMetrics().stream()
                .filter(s -> identifier.equalsIgnoreCase(s.getInstanceId()))
                .findFirst()
                .orElse(new ServerMetric());

        existing.setServerName(hostname != null ? hostname : identifier);
        existing.setInstanceId(identifier);
        existing.setRegion("REMOTE");
        existing.setServerType("AGENT");

        if (metric != null && value != null) {
            switch (metric.toLowerCase()) {
                case "cpu_usage", "cpu" -> existing.setCpuUsage(value);
                case "mem_usage", "memory_usage", "memory", "ram" -> existing.setMemoryUsage(value);
                case "disk_usage", "disk", "storage" -> existing.setDiskUsage(value);
                case "network_in", "network_in_kb" -> existing.setNetworkInKB(value);
                case "network_out", "network_out_kb" -> existing.setNetworkOutKB(value);
                case "disk_read_ops" -> existing.setDiskReadOps(((Number) valueObj).longValue());
                case "disk_write_ops" -> existing.setDiskWriteOps(((Number) valueObj).longValue());
                case "latency_ms", "latency" -> existing.setLatencyMs(value);
                default -> {
                }
            }
        }

        existing.setLastChecked(java.time.LocalDateTime.now());
        serverMonitoringService.updateStatus(existing);
        ServerMetric saved = serverMonitoringService.saveMetrics(existing);
        return saved;
    }
}