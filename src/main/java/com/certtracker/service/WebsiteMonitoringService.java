package com.certtracker.service;

import com.certtracker.entity.Website;
import com.certtracker.entity.WebsiteAlert;
import com.certtracker.repository.WebsiteRepository;
import com.certtracker.repository.WebsiteAlertRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class WebsiteMonitoringService {

    @Autowired
    private WebsiteRepository websiteRepository;

    @Autowired
    private WebsiteAlertRepository alertRepository;

    @Autowired
    private EmailNotificationService emailService;

    @Autowired(required = false)
    private AIService aiService;

    // History service
    @Autowired
    private MonitoringHistoryService historyService;

    // Automatic monitoring every 60 seconds
    @Scheduled(fixedRate = 60000)
    @Transactional
    public void monitorAllWebsites() {

        System.out.println("Automatic website monitoring started");

        List<Website> websites = websiteRepository.findAll();

        for (Website website : websites) {
            checkWebsite(website);
        }

        System.out.println("Automatic website monitoring completed");
    }

    // Check website and generate alerts on status changes
    public void checkWebsite(Website website) {

        String previousStatus = website.getStatus();

        long startTime = System.currentTimeMillis();

        try {

            URI uri = URI.create(website.getUrl());

            if (!"http".equalsIgnoreCase(uri.getScheme())
                    && !"https".equalsIgnoreCase(uri.getScheme())) {
                throw new IllegalArgumentException("Invalid URL");
            }

            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(10))
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .build();

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(uri)
                    .timeout(Duration.ofSeconds(15))
                    .GET()
                    .build();

            HttpResponse<Void> response = client.send(
                    request,
                    HttpResponse.BodyHandlers.discarding()
            );

            website.setHttpStatusCode(response.statusCode());

            website.setResponseTime(
                    System.currentTimeMillis() - startTime
            );

            if (response.statusCode() >= 200
                    && response.statusCode() < 400) {

                website.setStatus("UP");

            } else {

                website.setStatus("DOWN");
            }

        } catch (Exception e) {

            website.setStatus("DOWN");
            website.setHttpStatusCode(0);

            website.setResponseTime(
                    System.currentTimeMillis() - startTime
            );

            System.out.println(
                    "Website check failed: " + website.getUrl()
            );
        }

        website.setLastChecked(LocalDateTime.now());

        websiteRepository.save(website);

        // Save website monitoring history
        historyService.saveHistory(
                "WEBSITE",
                website.getId(),
                website.getWebsiteName(),
                website.getStatus(),
                website.getResponseTime() == null
                ? null
                : website.getResponseTime().intValue()
        );

        String currentStatus = website.getStatus();

        // DOWN alert only when status changes to DOWN
        if (!"DOWN".equals(previousStatus)
                && "DOWN".equals(currentStatus)) {

            createAlert(
                    website,
                    "DOWN",
                    "Website is DOWN: " + website.getUrl()
            );

        } // Recovery alert only when status changes from DOWN to UP
        else if ("DOWN".equals(previousStatus)
                && "UP".equals(currentStatus)) {

            createAlert(
                    website,
                    "RECOVERY",
                    "Website is UP again: " + website.getUrl()
            );
        }
    }

    // Manual website check using the same monitoring logic
    public Website checkWebsiteManually(Long id) {

        Website website = websiteRepository.findById(id)
                .orElseThrow(
                        () -> new RuntimeException("Website not found")
                );

        checkWebsite(website);

        return website;
    }

    // Create alert with duplicate prevention
    private void createAlert(
            Website website,
            String alertType,
            String message) {

        boolean duplicate = alertRepository
                .existsByWebsiteIdAndAlertTypeAndUrlAndCreatedAtAfter(
                        website.getId(),
                        alertType,
                        website.getUrl(),
                        LocalDateTime.now().minusMinutes(2)
                );

        if (duplicate) {

            System.out.println(
                    "Duplicate alert skipped: " + alertType
            );

            return;
        }

        WebsiteAlert alert = new WebsiteAlert();

        alert.setWebsiteId(website.getId());
        alert.setWebsiteName(website.getWebsiteName());
        alert.setUrl(website.getUrl());
        alert.setAlertType(alertType);
        alert.setMessage(message);

        // AI analysis for DOWN alerts
        if ("DOWN".equals(alertType)) {

            if (aiService != null) {
                try {

                    String details
                            = "Website URL: " + website.getUrl()
                            + ", HTTP Status Code: "
                            + website.getHttpStatusCode()
                            + ", Response Time: "
                            + website.getResponseTime() + " ms";

                    String analysis = aiService.analyzeAlert(
                            "WEBSITE DOWN",
                            website.getWebsiteName(),
                            details
                    );

                    alert.setAiAnalysis(analysis);

                    System.out.println("AI ANALYSIS COMPLETED");

                } catch (Exception e) {

                    alert.setAiAnalysis(
                            "AI analysis unavailable: " + e.getMessage()
                    );

                    System.out.println(
                            "AI analysis failed: " + e.getMessage()
                    );
                }
            } else {
                alert.setAiAnalysis(
                        "AI analysis unavailable: Ollama not configured. Set OLLAMA_BASE_URL to enable AI analysis."
                );
            }
        }

        alertRepository.save(alert);

        System.out.println(
                "WEBSITE ALERT CREATED: " + alertType
        );

        // Email notification
        String recipient = website.getNotificationEmail();

        if (recipient != null && !recipient.isBlank()) {

            String subject = "DOWN".equals(alertType)
                    ? "URGENT: Website is DOWN"
                    : "Website Recovery Notification";

            String emailMessage = message
                    + "\nWebsite: " + website.getWebsiteName()
                    + "\nURL: " + website.getUrl()
                    + "\nAlert Type: " + alertType
                    + "\nTime: " + LocalDateTime.now();

            if (alert.getAiAnalysis() != null) {

                emailMessage += "\n\nAI ANALYSIS:\n"
                        + alert.getAiAnalysis();
            }

            try {

                emailService.sendEmail(
                        recipient,
                        subject,
                        emailMessage
                );

                System.out.println(
                        "WEBSITE ALERT EMAIL SENT TO: " + recipient
                );

            } catch (Exception e) {

                System.out.println(
                        "WEBSITE ALERT EMAIL FAILED: " + e.getMessage()
                );
            }

        } else {

            System.out.println(
                    "Notification email not configured for: "
                    + website.getWebsiteName()
            );
        }
    }
}
