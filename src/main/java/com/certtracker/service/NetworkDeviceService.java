package com.certtracker.service;

import com.certtracker.entity.NetworkDevice;
import com.certtracker.entity.NetworkAlert;
import com.certtracker.repository.NetworkDeviceRepository;
import com.certtracker.repository.NetworkAlertRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class NetworkDeviceService {

    private final NetworkDeviceRepository repository;
    private final NetworkAlertRepository alertRepository;
    private final AIService aiService;
    private final MonitoringHistoryService historyService;
    private final EmailNotificationService emailService;

    @Value("${app.cloud-environment:false}")
    private boolean cloudEnvironment;

    public NetworkDeviceService(
            NetworkDeviceRepository repository,
            NetworkAlertRepository alertRepository,
            @Autowired(required = false) AIService aiService,
            MonitoringHistoryService historyService,
            EmailNotificationService emailService) {

        this.repository = repository;
        this.alertRepository = alertRepository;
        this.aiService = aiService;
        this.historyService = historyService;
        this.emailService = emailService;
    }

    public List<NetworkDevice> getAllDevices() {
        return repository.findAll();
    }

    public NetworkDevice saveDevice(NetworkDevice device) {
        device.setStatus("UNKNOWN");
        return repository.save(device);
    }

    public NetworkDevice updateDevice(
            Long id, NetworkDevice updatedDevice) {

        NetworkDevice device = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Device not found"));

        device.setDeviceName(updatedDevice.getDeviceName());
        device.setIpAddress(updatedDevice.getIpAddress());
        device.setDeviceType(updatedDevice.getDeviceType());
        device.setLocation(updatedDevice.getLocation());
        device.setNotificationEmail(updatedDevice.getNotificationEmail());

        return repository.save(device);
    }

    public void deleteDevice(Long id) {
        NetworkDevice device = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Device not found"));

        if ("Home WiFi Router".equals(device.getDeviceName())) {
            throw new RuntimeException(
                    "Real Home WiFi Router cannot be deleted");
        }

        repository.delete(device);
    }

    public NetworkDevice checkDevice(Long id) {

        NetworkDevice device = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Device not found"));

        String previousStatus = device.getStatus();
        long startTime = System.currentTimeMillis();

        try {
            ReachabilityResult result = checkReachabilityWithDetails(device.getIpAddress(), device.getDeviceType());
            long responseTime = System.currentTimeMillis() - startTime;

            device.setStatus(result.status());
            device.setResponseTime(result.reachable() ? responseTime : null);

        } catch (Exception e) {
            device.setStatus("DOWN");
            device.setResponseTime(null);
        }

        device.setLastChecked(LocalDateTime.now());

        NetworkDevice savedDevice = repository.save(device);

        historyService.saveHistory(
                "NETWORK",
                savedDevice.getId(),
                savedDevice.getDeviceName(),
                savedDevice.getStatus(),
                savedDevice.getResponseTime() == null
                ? null
                : savedDevice.getResponseTime().intValue()
        );

        if (!"DOWN".equals(previousStatus)
                && "DOWN".equals(savedDevice.getStatus())) {

            createAlert(
                    savedDevice,
                    "DOWN",
                    "Network device is DOWN: "
                    + savedDevice.getIpAddress()
            );
        }

        if ("DOWN".equals(previousStatus)
                && "UP".equals(savedDevice.getStatus())) {

            createAlert(
                    savedDevice,
                    "RECOVERY",
                    "Network device is UP again: "
                    + savedDevice.getIpAddress()
            );
        }

        return savedDevice;
    }

    private record ReachabilityResult(boolean reachable, String status) {}

    private ReachabilityResult checkReachabilityWithDetails(String ipAddress, String deviceType) {
        if (ipAddress == null || ipAddress.isBlank()) {
            return new ReachabilityResult(false, "DOWN");
        }

        String host = ipAddress.trim();
        int timeoutMs = 3000;

        if (isLocalhost(host)) {
            return new ReachabilityResult(true, "UP");
        }

        boolean isPrivate = isPrivateIP(host);

        if (isPrivate && cloudEnvironment) {
            // In cloud environment (Railway), private IPs are not reachable
            // Return a special status instead of DOWN to avoid false alerts
            return new ReachabilityResult(false, "UNREACHABLE_FROM_CLOUD");
        }

        if (isPrivate) {
            boolean reachable = checkTcpPort(host, getDefaultPort(deviceType), timeoutMs);
            return new ReachabilityResult(reachable, reachable ? "UP" : "DOWN");
        }

        boolean icmpReachable = checkIcmp(host, timeoutMs);
        if (icmpReachable) {
            return new ReachabilityResult(true, "UP");
        }

        boolean tcpReachable = checkTcpPort(host, getDefaultPort(deviceType), timeoutMs) ||
                               checkTcpPort(host, 80, timeoutMs) ||
                               checkHttpPort(host, timeoutMs);

        return new ReachabilityResult(tcpReachable, tcpReachable ? "UP" : "DOWN");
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

    private int getDefaultPort(String deviceType) {
        if (deviceType == null) return 80;
        return switch (deviceType.toUpperCase()) {
            case "ROUTER", "SWITCH", "FIREWALL" -> 22;
            case "SERVER" -> 22;
            case "COMPUTER" -> 3389;
            default -> 80;
        };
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

    private void createAlert(
            NetworkDevice device,
            String alertType,
            String message) {

        NetworkAlert alert = new NetworkAlert();

        alert.setDeviceId(device.getId());
        alert.setDeviceName(device.getDeviceName());
        alert.setIpAddress(device.getIpAddress());
        alert.setAlertType(alertType);
        alert.setMessage(message);

        if ("DOWN".equals(alertType)) {
            if (aiService != null) {
                try {
                    String details
                            = "Device Type: " + device.getDeviceType()
                            + ", IP Address: " + device.getIpAddress()
                            + ", Location: " + device.getLocation()
                            + ", Status: DOWN"
                            + ", Response Time: Not available";

                    String analysis = aiService.analyzeAlert(
                            "NETWORK DEVICE DOWN",
                            device.getDeviceName(),
                            details
                    );

                    alert.setAiAnalysis(analysis);

                } catch (Exception e) {
                    alert.setAiAnalysis(
                            "AI analysis is currently unavailable."
                    );

                    System.out.println(
                            "Network AI analysis failed: "
                            + e.getMessage()
                    );
                }
            } else {
                alert.setAiAnalysis(
                        "AI analysis unavailable: Ollama not configured. Set OLLAMA_BASE_URL to enable AI analysis."
                );
            }
        }

        NetworkAlert savedAlert = alertRepository.save(alert);

        String recipient = device.getNotificationEmail();

        if (recipient != null && !recipient.trim().isEmpty()) {

            String subject
                    = "NETWORK " + alertType + " ALERT - "
                    + device.getDeviceName();

            String emailMessage
                    = "Network Monitoring Alert\n\n"
                    + "Device Name: " + device.getDeviceName() + "\n"
                    + "IP Address: " + device.getIpAddress() + "\n"
                    + "Device Type: " + device.getDeviceType() + "\n"
                    + "Location: " + device.getLocation() + "\n"
                    + "Alert Type: " + alertType + "\n"
                    + "Status: " + device.getStatus() + "\n"
                    + "Message: " + message + "\n"
                    + "Alert Time: " + LocalDateTime.now() + "\n\n"
                    + "AI Analysis: "
                    + (savedAlert.getAiAnalysis() == null
                    ? "Not available"
                    : savedAlert.getAiAnalysis());

            try {
                emailService.sendEmail(
                        recipient,
                        subject,
                        emailMessage
                );

                System.out.println(
                        "NETWORK ALERT EMAIL SENT TO: " + recipient
                );

            } catch (Exception e) {
                System.out.println(
                        "NETWORK ALERT EMAIL FAILED: "
                        + e.getMessage()
                );
            }

        } else {
            System.out.println(
                    "No notification email configured for: "
                    + device.getDeviceName()
            );
        }
    }

    @Scheduled(fixedRate = 60000)
    @Transactional
    public void monitorAllDevices() {

        List<NetworkDevice> devices = repository.findAll();

        for (NetworkDevice device : devices) {
            try {
                checkDevice(device.getId());
            } catch (Exception e) {
                System.out.println(
                        "Network monitoring failed for: "
                        + device.getDeviceName());
            }
        }

        System.out.println(
                "Automatic network monitoring completed");
    }
}
