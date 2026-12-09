package com.certtracker.controller;

import com.certtracker.entity.ServerAlert;
import com.certtracker.entity.ServerMetric;
import com.certtracker.entity.ServerNode;
import com.certtracker.repository.ServerAlertRepository;
import com.certtracker.repository.ServerNodeRepository;
import com.certtracker.service.ServerMonitoringService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.InetAddress;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/servers")
@CrossOrigin(origins = "*")
public class ServerController {

    @Autowired
    private ServerNodeRepository serverRepository;

    @Autowired
    private ServerAlertRepository serverAlertRepository;

    @Autowired
    private ServerMonitoringService serverMonitoringService;

    @GetMapping
    public List<ServerNode> getAllServers() {
        return serverRepository.findAll();
    }

    @GetMapping("/metrics")
    public List<ServerNode> getServerMetrics() {
        return serverRepository.findAll();
    }

    @PostMapping
    public ServerNode createServer(@RequestBody ServerNode server) {
        ServerNode saved = serverRepository.save(server);
        probeAndComputeMetrics(saved);
        return serverRepository.save(saved);
    }

    @PostMapping({"/{id}/check", "/{id}/refresh"})
    public ResponseEntity<ServerNode> checkSingleServer(@PathVariable Long id) {
        Optional<ServerNode> opt = serverRepository.findById(id);
        if (opt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        ServerNode server = opt.get();
        probeAndComputeMetrics(server);
        return ResponseEntity.ok(serverRepository.save(server));
    }

    @PostMapping("/check-all")
    public List<ServerNode> checkAllServers() {
        List<ServerNode> servers = serverRepository.findAll();
        for (ServerNode srv : servers) {
            probeAndComputeMetrics(srv);
        }
        return serverRepository.saveAll(servers);
    }

    @DeleteMapping({"/{id}", "/delete/{id}"})
    public ResponseEntity<?> deleteServer(@PathVariable Long id) {
        if (!serverRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        serverRepository.deleteById(id);
        return ResponseEntity.ok().body("Server deleted successfully");
    }

    private void probeAndComputeMetrics(ServerNode srv) {
        srv.setLastChecked(LocalDateTime.now());
        boolean reachable = true;

        try {
            String host = srv.getIpAddress();
            if (host != null && !host.isBlank()) {
                reachable = InetAddress.getByName(host.trim()).isReachable(2000);
            }
        } catch (Exception e) {
            reachable = false;
        }

        if ("127.0.0.1".equals(srv.getIpAddress()) || "localhost".equalsIgnoreCase(srv.getIpAddress())) {
            reachable = true;
        }

        if (!reachable) {
            srv.setStatus("OFFLINE");
            srv.setCpuUsage(0.0);
            srv.setMemoryUsage(0.0);
            srv.setIoWait(0.0);
            srv.setLoadAverage("0.00");

            createServerAlertIfNew(
                    srv,
                    "SERVER_OFFLINE",
                    "CRITICAL",
                    "Server " + srv.getHostname() + " (" + srv.getIpAddress() + ") is unreachable.",
                    "Root Cause: ICMP/TCP heartbeat failed after 2000ms. Action: Check VM power state, firewall rules, and network interface."
            );
            return;
        }

        // Delegate real telemetry collection (OSHI / CloudWatch / reachability metrics) to ServerMonitoringService
        ServerMetric sample = new ServerMetric();
        sample.setServerName(srv.getHostname() != null ? srv.getHostname() : srv.getIpAddress());
        sample.setInstanceId(srv.getIpAddress());
        sample.setRegion(srv.getEnvironment() != null ? srv.getEnvironment() : "DEFAULT");
        sample.setDiskUsage(srv.getDiskUsage());

        ServerMetric collected = serverMonitoringService.saveMetrics(sample);

        double cpu = collected.getCpuUsage() != null ? collected.getCpuUsage() : 0.0;
        double ram = collected.getMemoryUsage() != null ? collected.getMemoryUsage() : 0.0;
        double disk = collected.getDiskUsage() != null ? collected.getDiskUsage() : 0.0;

        srv.setCpuUsage(cpu);
        srv.setMemoryUsage(ram);
        srv.setDiskUsage(disk);
        if (collected.getUptime() != null) {
            srv.setUptime(collected.getUptime());
        }
        if (srv.getIoWait() == null) {
            srv.setIoWait(0.0);
        }
        int cores = (srv.getCpuCores() != null && srv.getCpuCores() > 0) ? srv.getCpuCores() : 1;
        double load = Math.round((cpu / 100.0) * cores * 100.0) / 100.0;
        srv.setLoadAverage(String.valueOf(load));

        if (cpu >= 90 || ram >= 95 || disk >= 90) {
            srv.setStatus("CRITICAL");
            createServerAlertIfNew(
                    srv,
                    "HIGH_RESOURCE_SATURATION",
                    "CRITICAL",
                    "Critical load on " + srv.getHostname() + " (CPU: " + cpu + "%, RAM: " + ram + "%, Disk: " + disk + "%).",
                    "Root Cause: Compute or memory saturation crossed critical threshold. Action: Inspect active processes and scale worker processes."
            );
        } else if (cpu >= 70 || ram >= 80 || disk >= 80) {
            srv.setStatus("WARNING");
            createServerAlertIfNew(
                    srv,
                    "ELEVATED_LOAD_WARNING",
                    "WARNING",
                    "High load warning on " + srv.getHostname() + " (CPU: " + cpu + "%, RAM: " + ram + "%, Disk: " + disk + "%).",
                    "Root Cause: Sustained resource utilization above warning threshold. Action: Inspect active processes and clear stale logs if disk > 80%."
            );
        } else {
            srv.setStatus("HEALTHY");
        }
    }

    private void createServerAlertIfNew(ServerNode srv, String alertType, String severity, String message, String aiAnalysis) {
        if (srv.getId() != null) {
            boolean exists = serverAlertRepository.findAll().stream().anyMatch(a
                    -> srv.getId().equals(a.getServerId())
                    && alertType.equals(a.getAlertType())
                    && severity.equals(a.getSeverity())
                    && !a.isAcknowledged()
            );
            if (exists) {
                return;
            }
        }

        ServerAlert alert = new ServerAlert();
        alert.setServerId(srv.getId());
        alert.setServerName(srv.getHostname());
        alert.setInstanceId(srv.getIpAddress());
        alert.setAlertType(alertType);
        alert.setSeverity(severity);
        alert.setMessage(message);
        alert.setAiAnalysis(aiAnalysis);
        alert.setAcknowledged(false);
        alert.setRead(false);
        serverAlertRepository.save(alert);
    }
}
