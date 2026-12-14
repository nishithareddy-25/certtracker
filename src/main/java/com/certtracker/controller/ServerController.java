package com.certtracker.controller;

import com.certtracker.entity.ServerAlert;
import com.certtracker.entity.ServerMetric;
import com.certtracker.entity.ServerNode;
import com.certtracker.repository.ServerAlertRepository;
import com.certtracker.repository.ServerNodeRepository;
import com.certtracker.service.ServerMonitoringService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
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

    @Value("${app.cloud-environment:false}")
    private boolean cloudEnvironment;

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
        if (server.getIpAddress() != null && !server.getIpAddress().isBlank()
                && serverRepository.existsByIpAddressIgnoreCase(server.getIpAddress().trim())) {
            throw new IllegalArgumentException(
                    "A server with IP address " + server.getIpAddress() + " already exists");
        }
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
        String host = srv.getIpAddress();
        boolean reachable = true;

        if (host != null && !host.isBlank()) {
            reachable = checkReachability(host.trim());
        }

        if (!reachable) {
            if (isPrivateIP(host.trim()) && cloudEnvironment) {
                // In cloud environment (Railway), private IPs are not reachable.
                // Do NOT zero out metrics — keep last known values and mark UNKNOWN
                srv.setStatus("UNKNOWN");
                srv.setLastChecked(LocalDateTime.now());
                return;
            }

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
                    "Root Cause: ICMP/TCP/HTTP heartbeat failed. Action: Check VM power state, firewall rules, and network interface."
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

    private boolean checkReachability(String host) {
        if (host == null || host.isBlank()) {
            return false;
        }

        int timeoutMs = 2000;

        if (isLocalhost(host)) {
            return true;
        }

        if (isPrivateIP(host)) {
            if (cloudEnvironment) {
                return false;
            }
            return checkTcpPort(host, 22, timeoutMs);
        }

        boolean icmpReachable = checkIcmp(host, timeoutMs);
        if (icmpReachable) {
            return true;
        }

        return checkTcpPort(host, 22, timeoutMs) || checkTcpPort(host, 80, timeoutMs) || checkHttpPort(host, timeoutMs);
    }

    private boolean isLocalhost(String host) {
        return "127.0.0.1".equals(host) ||
               "localhost".equalsIgnoreCase(host) ||
               "::1".equals(host) ||
               host.startsWith("127.");
    }

    private boolean isPrivateIP(String host) {
        try {
            InetAddress address = InetAddress.getByName(host);
            return address.isSiteLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress();
        } catch (Exception e) {
            return false;
        }
    }

    private boolean checkIcmp(String host, int timeoutMs) {
        try {
            InetAddress address = InetAddress.getByName(host);
            return address.isReachable(timeoutMs);
        } catch (Exception e) {
            return false;
        }
    }

    private boolean checkTcpPort(String host, int port, int timeoutMs) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), timeoutMs);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private boolean checkHttpPort(String host, int timeoutMs) {
        try {
            URL url = new URL("http://" + host);
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(timeoutMs);
            connection.setReadTimeout(timeoutMs);
            connection.setRequestMethod("HEAD");
            connection.setInstanceFollowRedirects(true);
            int responseCode = connection.getResponseCode();
            return responseCode >= 200 && responseCode < 500;
        } catch (Exception e) {
            try {
                URL url = new URL("https://" + host);
                HttpURLConnection connection = (HttpURLConnection) url.openConnection();
                connection.setConnectTimeout(timeoutMs);
                connection.setReadTimeout(timeoutMs);
                connection.setRequestMethod("HEAD");
                connection.setInstanceFollowRedirects(true);
                int responseCode = connection.getResponseCode();
                return responseCode >= 200 && responseCode < 500;
            } catch (Exception ex) {
                return false;
            }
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
