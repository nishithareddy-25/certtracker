package com.certtracker.controller;

import com.certtracker.dto.AgentTelemetryRequest;
import com.certtracker.entity.EndpointDevice;
import com.certtracker.entity.NetworkDevice;
import com.certtracker.entity.ServerMetric;
import com.certtracker.repository.EndpointDeviceRepository;
import com.certtracker.repository.NetworkDeviceRepository;
import com.certtracker.repository.ServerMetricRepository;
import com.certtracker.service.ServerMonitoringService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/agent")
@CrossOrigin(origins = "*")
public class AgentTelemetryController {

    private final EndpointDeviceRepository endpointRepository;
    private final ServerMetricRepository serverMetricRepository;
    private final NetworkDeviceRepository networkDeviceRepository;
    private final ServerMonitoringService serverMonitoringService;

    public AgentTelemetryController(
            EndpointDeviceRepository endpointRepository,
            ServerMetricRepository serverMetricRepository,
            NetworkDeviceRepository networkDeviceRepository,
            ServerMonitoringService serverMonitoringService) {
        this.endpointRepository = endpointRepository;
        this.serverMetricRepository = serverMetricRepository;
        this.networkDeviceRepository = networkDeviceRepository;
        this.serverMonitoringService = serverMonitoringService;
    }

    @PostMapping("/heartbeat")
    public ResponseEntity<Map<String, Object>> receiveTelemetry(@RequestBody AgentTelemetryRequest request) {
        try {
            String identifier = request.getIdentifier();
            if (identifier == null || identifier.isBlank()) {
                return ResponseEntity.badRequest().body(Map.of(
                        "status", "error",
                        "message", "endpointId or hostname is required"
                ));
            }

            // Find or create endpoint device
            EndpointDevice endpoint = findOrCreateEndpoint(request);
            endpoint.setCpuUsage(request.getCpuUsage());
            endpoint.setMemoryUsage(request.getMemoryUsage());
            endpoint.setDiskUsage(request.getDiskUsage());
            endpoint.setIpAddress(request.getIpAddress());
            endpoint.setOperatingSystem(request.getOperatingSystem());
            endpoint.setLastChecked(LocalDateTime.now());
            endpoint.setStatus(computeStatus(request.getCpuUsage(), request.getMemoryUsage(), request.getDiskUsage()));
            endpoint = endpointRepository.save(endpoint);

            // Auto-sync: Create/update corresponding ServerMetric
            ServerMetric serverMetric = syncServerMetric(endpoint, request);

            // Auto-sync: Create/update corresponding NetworkDevice
            NetworkDevice networkDevice = syncNetworkDevice(endpoint, request);

            return ResponseEntity.ok(Map.of(
                    "status", "success",
                    "message", "Telemetry received and synced",
                    "endpointId", endpoint.getId(),
                    "endpointName", endpoint.getDeviceName(),
                    "serverMetricId", serverMetric.getId(),
                    "networkDeviceId", networkDevice.getId(),
                    "cpuUsage", endpoint.getCpuUsage(),
                    "memoryUsage", endpoint.getMemoryUsage(),
                    "diskUsage", endpoint.getDiskUsage()
            ));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of(
                    "status", "error",
                    "message", "Failed to process telemetry: " + e.getMessage()
            ));
        }
    }

    private EndpointDevice findOrCreateEndpoint(AgentTelemetryRequest request) {
        String identifier = request.getIdentifier();

        // Try to find by hostname first
        if (request.getHostname() != null && !request.getHostname().isBlank()) {
            Optional<EndpointDevice> byHostname = endpointRepository.findAll().stream()
                    .filter(d -> request.getHostname().equalsIgnoreCase(d.getHostname()))
                    .findFirst();
            if (byHostname.isPresent()) {
                return byHostname.get();
            }
        }

        // Try to find by endpointId
        if (request.getEndpointId() != null && !request.getEndpointId().isBlank()) {
            Optional<EndpointDevice> byId = endpointRepository.findAll().stream()
                    .filter(d -> request.getEndpointId().equalsIgnoreCase(d.getHostname()) ||
                            (d.getId() != null && request.getEndpointId().equals(d.getId().toString())))
                    .findFirst();
            if (byId.isPresent()) {
                return byId.get();
            }
        }

        // Create new endpoint
        EndpointDevice endpoint = new EndpointDevice();
        endpoint.setHostname(request.getHostname() != null ? request.getHostname() : identifier);
        endpoint.setDeviceName(request.getHostname() != null ? request.getHostname() : identifier);
        endpoint.setEmployeeName("Agent User");
        return endpoint;
    }

    private ServerMetric syncServerMetric(EndpointDevice endpoint, AgentTelemetryRequest request) {
        String instanceId = "endpoint-" + endpoint.getHostname().toLowerCase().replaceAll("[^a-z0-9]", "-");

        ServerMetric serverMetric = serverMetricRepository.findAll().stream()
                .filter(s -> instanceId.equalsIgnoreCase(s.getInstanceId()))
                .findFirst()
                .orElse(new ServerMetric());

        serverMetric.setServerName(endpoint.getDeviceName());
        serverMetric.setInstanceId(instanceId);
        serverMetric.setRegion("ENDPOINT_AGENT");
        serverMetric.setServerType("CLIENT_AGENT");
        serverMetric.setCpuUsage(request.getCpuUsage());
        serverMetric.setMemoryUsage(request.getMemoryUsage());
        serverMetric.setDiskUsage(request.getDiskUsage());
        serverMetric.setLastChecked(LocalDateTime.now());

        serverMonitoringService.updateStatus(serverMetric);
        return serverMetricRepository.save(serverMetric);
    }

    private NetworkDevice syncNetworkDevice(EndpointDevice endpoint, AgentTelemetryRequest request) {
        final String ipAddress = (request.getIpAddress() != null && !request.getIpAddress().isBlank())
                ? request.getIpAddress()
                : "127.0.0.1";

        NetworkDevice networkDevice = networkDeviceRepository.findAll().stream()
                .filter(n -> ipAddress.equals(n.getIpAddress()))
                .findFirst()
                .orElse(new NetworkDevice());

        networkDevice.setDeviceName(endpoint.getDeviceName());
        networkDevice.setIpAddress(ipAddress);
        networkDevice.setDeviceType("ENDPOINT_AGENT");
        networkDevice.setLocation(endpoint.getOperatingSystem() != null ? endpoint.getOperatingSystem() : "Unknown OS");
        networkDevice.setStatus(endpoint.getStatus() != null ? endpoint.getStatus() : "UNKNOWN");
        networkDevice.setLastChecked(LocalDateTime.now());

        return networkDeviceRepository.save(networkDevice);
    }

    private String computeStatus(Double cpu, Double memory, Double disk) {
        if (cpu == null || memory == null || disk == null) {
            return "UNKNOWN";
        } else if (cpu >= 90 || memory >= 90 || disk >= 90) {
            return "CRITICAL";
        } else if (cpu >= 75 || memory >= 75 || disk >= 75) {
            return "WARNING";
        } else {
            return "NORMAL";
        }
    }
}