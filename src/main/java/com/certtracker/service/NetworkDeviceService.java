package com.certtracker.service;

import com.certtracker.entity.NetworkDevice;
import com.certtracker.entity.NetworkAlert;
import com.certtracker.repository.NetworkDeviceRepository;
import com.certtracker.repository.NetworkAlertRepository;

import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;

import java.net.InetAddress;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class NetworkDeviceService {

    private final NetworkDeviceRepository repository;
    private final NetworkAlertRepository alertRepository;
    private final AIService aiService;
    private final MonitoringHistoryService historyService;
    private final EmailNotificationService emailService;

    public NetworkDeviceService(
            NetworkDeviceRepository repository,
            NetworkAlertRepository alertRepository,
            AIService aiService,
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
            InetAddress address
                    = InetAddress.getByName(device.getIpAddress());

            boolean reachable = address.isReachable(3000);

            long responseTime
                    = System.currentTimeMillis() - startTime;

            device.setStatus(reachable ? "UP" : "DOWN");
            device.setResponseTime(reachable ? responseTime : null);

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
                        "AI analysis is currently unavailable.");

                System.out.println(
                        "Network AI analysis failed: "
                        + e.getMessage()
                );
            }
        }

        NetworkAlert savedAlert = alertRepository.save(alert);

        // Send email notification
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
