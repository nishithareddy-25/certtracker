package com.certtracker.service;

import com.certtracker.entity.EndpointDevice;
import com.certtracker.entity.EndpointAlert;
import com.certtracker.entity.NetworkDevice;
import com.certtracker.entity.ServerMetric;
import com.certtracker.repository.EndpointDeviceRepository;
import com.certtracker.repository.EndpointAlertRepository;
import com.certtracker.repository.NetworkDeviceRepository;
import com.certtracker.repository.ServerMetricRepository;
import com.certtracker.service.ServerMonitoringService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class EndpointMonitoringService {

    private final EndpointDeviceRepository repository;
    private final EndpointAlertRepository alertRepository;
    private final ServerMetricRepository serverMetricRepository;
    private final NetworkDeviceRepository networkDeviceRepository;
    private final ServerMonitoringService serverMonitoringService;
    private final AIService aiService;
    private final EndpointSystemMetricsService metricsService;

    public EndpointMonitoringService(
            EndpointDeviceRepository repository,
            EndpointAlertRepository alertRepository,
            ServerMetricRepository serverMetricRepository,
            NetworkDeviceRepository networkDeviceRepository,
            ServerMonitoringService serverMonitoringService,
            @Autowired(required = false) AIService aiService,
            EndpointSystemMetricsService metricsService) {

        this.repository = repository;
        this.alertRepository = alertRepository;
        this.serverMetricRepository = serverMetricRepository;
        this.networkDeviceRepository = networkDeviceRepository;
        this.serverMonitoringService = serverMonitoringService;
        this.aiService = aiService;
        this.metricsService = metricsService;
    }

    public List<EndpointDevice> getAllDevices() {
        return repository.findAll();
    }

    public EndpointDevice addDevice(EndpointDevice device) {
        if (device.getHostname() != null && !device.getHostname().isBlank()
                && repository.existsByHostnameIgnoreCase(device.getHostname().trim())) {
            throw new IllegalArgumentException(
                    "An endpoint device with hostname " + device.getHostname() + " already exists");
        }
        updateStatus(device);
        EndpointDevice saved = repository.save(device);
        generateAlerts(saved);
        // Auto-sync: Create corresponding ServerMetric and NetworkDevice
        syncServerMetric(saved);
        syncNetworkDevice(saved);
        return saved;
    }

    public EndpointDevice getDeviceById(Long id) {
        return repository.findById(id)
                .orElseThrow(()
                        -> new RuntimeException("Endpoint device not found"));
    }

    public EndpointDevice updateDevice(
            Long id, EndpointDevice updatedDevice) {

        EndpointDevice device = getDeviceById(id);

        device.setEmployeeId(updatedDevice.getEmployeeId());
        device.setEmployeeName(updatedDevice.getEmployeeName());
        device.setDeviceName(updatedDevice.getDeviceName());
        device.setHostname(updatedDevice.getHostname());
        device.setIpAddress(updatedDevice.getIpAddress());
        device.setOperatingSystem(updatedDevice.getOperatingSystem());
        device.setCpuUsage(updatedDevice.getCpuUsage());
        device.setMemoryUsage(updatedDevice.getMemoryUsage());
        device.setDiskUsage(updatedDevice.getDiskUsage());

        updateStatus(device);

        EndpointDevice saved = repository.save(device);
        generateAlerts(saved);
        // Auto-sync: Update corresponding ServerMetric and NetworkDevice
        syncServerMetric(saved);
        syncNetworkDevice(saved);

        return saved;
    }

    // Delete endpoint device
    public void deleteDevice(Long id) {

        EndpointDevice device = getDeviceById(id);

        // Auto-sync: Delete corresponding ServerMetric and NetworkDevice
        deleteSyncedEntities(device);

        repository.delete(device);
    }

    // Collect actual laptop metrics every 30 seconds
    @Scheduled(fixedRate = 30000, initialDelay = 10000)
    @Transactional
    public void collectLaptopMetrics() {

        try {
            Map<String, Object> metrics
                    = metricsService.getSystemMetrics();

            String currentHostname
                    = String.valueOf(metrics.get("hostname"));

            List<EndpointDevice> devices = repository.findAll();

            for (EndpointDevice device : devices) {

                if (device.getHostname() == null
                        || !device.getHostname()
                                .equalsIgnoreCase(currentHostname)) {
                    continue;
                }

                device.setCpuUsage(
                        ((Number) metrics.get("cpuUsage")).doubleValue());

                device.setMemoryUsage(
                        ((Number) metrics.get("memoryUsage")).doubleValue());

                device.setDiskUsage(
                        ((Number) metrics.get("diskUsage")).doubleValue());

                updateStatus(device);

                EndpointDevice saved = repository.save(device);

                generateAlerts(saved);
                // Auto-sync: Update corresponding entities
                syncServerMetric(saved);
                syncNetworkDevice(saved);

                System.out.println(
                        "ENDPOINT METRICS UPDATED: "
                        + saved.getDeviceName()
                        + " | CPU: " + saved.getCpuUsage()
                        + "% | Memory: " + saved.getMemoryUsage()
                        + "% | Disk: " + saved.getDiskUsage() + "%"
                );
            }

        } catch (Exception e) {
            System.err.println(
                    "Endpoint metrics collection failed: "
                    + e.getMessage());
        }
    }

    private void updateStatus(EndpointDevice device) {

        Double cpu = device.getCpuUsage();
        Double memory = device.getMemoryUsage();
        Double disk = device.getDiskUsage();

        if (cpu == null || memory == null || disk == null) {
            device.setStatus("UNKNOWN");
        } else if (cpu >= 90 || memory >= 90 || disk >= 90) {
            device.setStatus("CRITICAL");
        } else if (cpu >= 75 || memory >= 75 || disk >= 75) {
            device.setStatus("WARNING");
        } else {
            device.setStatus("NORMAL");
        }
    }

    private void generateAlerts(EndpointDevice device) {

        checkThreshold(device, "CPU_USAGE", device.getCpuUsage());
        checkThreshold(device, "MEMORY_USAGE", device.getMemoryUsage());
        checkThreshold(device, "DISK_USAGE", device.getDiskUsage());
    }

    private void checkThreshold(
            EndpointDevice device, String alertType, Double usage) {

        if (usage == null || usage < 75) {
            return;
        }

        String severity = usage >= 90 ? "CRITICAL" : "WARNING";

        boolean exists = alertRepository
                .existsByDeviceIdAndAlertTypeAndSeverityAndAcknowledgedFalse(
                        device.getId(), alertType, severity);

        if (exists) {
            return;
        }

        EndpointAlert alert = new EndpointAlert();

        alert.setDeviceId(device.getId());
        alert.setDeviceName(device.getDeviceName());
        alert.setEmployeeName(device.getEmployeeName());
        alert.setAlertType(alertType);
        alert.setSeverity(severity);

        alert.setMessage(
                device.getDeviceName() + " has " + alertType
                + " of " + usage + "%. Threshold: "
                + (severity.equals("CRITICAL") ? "90%" : "75%"));

        if (aiService != null) {
            try {
                String details
                        = "Device Name: " + device.getDeviceName()
                        + ", Employee: " + device.getEmployeeName()
                        + ", Hostname: " + device.getHostname()
                        + ", IP Address: " + device.getIpAddress()
                        + ", Alert Type: " + alertType
                        + ", Severity: " + severity
                        + ", CPU Usage: " + device.getCpuUsage() + "%"
                        + ", Memory Usage: " + device.getMemoryUsage() + "%"
                        + ", Disk Usage: " + device.getDiskUsage() + "%"
                        + ", Overall Status: " + device.getStatus();

                String analysis = aiService.analyzeAlert(
                        alertType, device.getDeviceName(), details);

                alert.setAiAnalysis(analysis);

            } catch (Exception e) {
                alert.setAiAnalysis(
                        "AI analysis unavailable: " + e.getMessage());
            }
        } else {
            alert.setAiAnalysis(
                    "AI analysis unavailable: Ollama not configured. Set OLLAMA_BASE_URL to enable AI analysis.");
        }

        alertRepository.save(alert);
    }

    // ===== AUTO-SYNC METHODS =====

    private void syncServerMetric(EndpointDevice endpoint) {
        String instanceId = "endpoint-" + endpoint.getHostname().toLowerCase().replaceAll("[^a-z0-9]", "-");

        ServerMetric serverMetric = serverMetricRepository.findAll().stream()
                .filter(s -> instanceId.equalsIgnoreCase(s.getInstanceId()))
                .findFirst()
                .orElse(new ServerMetric());

        serverMetric.setServerName(endpoint.getDeviceName());
        serverMetric.setInstanceId(instanceId);
        serverMetric.setRegion("ENDPOINT_AGENT");
        serverMetric.setServerType("CLIENT_AGENT");
        serverMetric.setCpuUsage(endpoint.getCpuUsage());
        serverMetric.setMemoryUsage(endpoint.getMemoryUsage());
        serverMetric.setDiskUsage(endpoint.getDiskUsage());
        serverMetric.setLastChecked(LocalDateTime.now());

        serverMonitoringService.updateStatus(serverMetric);
        serverMetricRepository.save(serverMetric);
    }

    private void syncNetworkDevice(EndpointDevice endpoint) {
        final String ipAddress = (endpoint.getIpAddress() != null && !endpoint.getIpAddress().isBlank())
                ? endpoint.getIpAddress()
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

        networkDeviceRepository.save(networkDevice);
    }

    private void deleteSyncedEntities(EndpointDevice endpoint) {
        String instanceId = "endpoint-" + endpoint.getHostname().toLowerCase().replaceAll("[^a-z0-9]", "-");

        // Delete ServerMetric
        serverMetricRepository.findAll().stream()
                .filter(s -> instanceId.equalsIgnoreCase(s.getInstanceId()))
                .findFirst()
                .ifPresent(serverMetricRepository::delete);

        // Delete NetworkDevice
        String ipAddress = endpoint.getIpAddress() != null ? endpoint.getIpAddress() : "127.0.0.1";
        networkDeviceRepository.findAll().stream()
                .filter(n -> ipAddress.equals(n.getIpAddress()))
                .findFirst()
                .ifPresent(networkDeviceRepository::delete);
    }
}
