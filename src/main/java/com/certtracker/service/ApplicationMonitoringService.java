package com.certtracker.service;

import com.certtracker.entity.MonitoredApplication;
import com.certtracker.entity.ApplicationAlert;
import com.certtracker.repository.MonitoredApplicationRepository;
import com.certtracker.repository.ApplicationAlertRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;

import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class ApplicationMonitoringService {

    private final MonitoredApplicationRepository repository;
    private final ApplicationAlertRepository alertRepository;
    private final AIService aiService;
    private final MonitoringHistoryService historyService;

    public ApplicationMonitoringService(
            MonitoredApplicationRepository repository,
            ApplicationAlertRepository alertRepository,
            @Autowired(required = false) AIService aiService,
            MonitoringHistoryService historyService) {

        this.repository = repository;
        this.alertRepository = alertRepository;
        this.aiService = aiService;
        this.historyService = historyService;
    }

    public List<MonitoredApplication> getAllApplications() {
        return repository.findAll();
    }

    public MonitoredApplication getApplicationById(Long id) {
        return repository.findById(id)
                .orElseThrow(()
                        -> new RuntimeException("Application not found"));
    }

    // Add application with duplicate validation
    public MonitoredApplication addApplication(
            MonitoredApplication application) {

        boolean exists
                = repository.existsByApplicationUrlIgnoreCaseAndEnvironmentIgnoreCase(
                        application.getApplicationUrl(),
                        application.getEnvironment()
                );

        if (exists) {
            throw new RuntimeException(
                    "Application with this URL and environment already exists");
        }

        application.setStatus("UNKNOWN");
        application.setResponseTime(null);
        application.setHttpStatusCode(null);
        application.setErrorMessage(null);

        return repository.save(application);
    }

    // Update application with duplicate validation
    public MonitoredApplication updateApplication(
            Long id, MonitoredApplication updated) {

        MonitoredApplication application = getApplicationById(id);

        boolean exists
                = repository.existsByApplicationUrlIgnoreCaseAndEnvironmentIgnoreCaseAndIdNot(
                        updated.getApplicationUrl(),
                        updated.getEnvironment(),
                        id
                );

        if (exists) {
            throw new RuntimeException(
                    "Another application with this URL and environment already exists");
        }

        application.setApplicationName(updated.getApplicationName());
        application.setApplicationType(updated.getApplicationType());
        application.setApplicationUrl(updated.getApplicationUrl());
        application.setEnvironment(updated.getEnvironment());

        return repository.save(application);
    }

    public MonitoredApplication checkManually(Long id) {
        MonitoredApplication application = getApplicationById(id);
        return checkApplication(application);
    }

    @Scheduled(fixedRate = 60000)
    @Transactional
    public void monitorAllApplications() {

        List<MonitoredApplication> applications = repository.findAll();

        for (MonitoredApplication application : applications) {
            try {
                checkApplication(application);
            } catch (Exception e) {
                System.out.println(
                        "Application monitoring error: " + e.getMessage());
            }
        }

        System.out.println(
                "Automatic application monitoring completed");
    }

    // Prevent simultaneous checks within this service instance
    private synchronized MonitoredApplication checkApplication(
            MonitoredApplication application) {

        MonitoredApplication latestApplication
                = getApplicationById(application.getId());

        String previousStatus = latestApplication.getStatus();

        long startTime = System.currentTimeMillis();

        HttpURLConnection connection = null;

        try {
            URI uri = URI.create(
                    latestApplication.getApplicationUrl());

            if (!"http".equalsIgnoreCase(uri.getScheme())
                    && !"https".equalsIgnoreCase(uri.getScheme())) {

                throw new IllegalArgumentException(
                        "Only HTTP and HTTPS URLs are supported");
            }

            URL url = uri.toURL();

            connection = (HttpURLConnection) url.openConnection();

            connection.setRequestMethod("GET");
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(15000);
            connection.setInstanceFollowRedirects(true);

            int statusCode = connection.getResponseCode();

            int responseTime
                    = (int) (System.currentTimeMillis() - startTime);

            latestApplication.setResponseTime(responseTime);
            latestApplication.setHttpStatusCode(statusCode);
            latestApplication.setLastChecked(LocalDateTime.now());

            if (statusCode >= 200 && statusCode < 400) {
                latestApplication.setStatus("UP");
                latestApplication.setErrorMessage(null);
            } else {
                latestApplication.setStatus("DOWN");
                latestApplication.setErrorMessage(
                        "HTTP error: " + statusCode);
            }

        } catch (Exception e) {

            latestApplication.setStatus("DOWN");
            latestApplication.setHttpStatusCode(0);

            latestApplication.setResponseTime(
                    (int) (System.currentTimeMillis() - startTime));

            latestApplication.setErrorMessage(e.getMessage());
            latestApplication.setLastChecked(LocalDateTime.now());

        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }

        MonitoredApplication saved
                = repository.save(latestApplication);

        // Save application monitoring history
        historyService.saveHistory(
                "APPLICATION",
                saved.getId(),
                saved.getApplicationName(),
                saved.getStatus(),
                saved.getResponseTime()
        );

        // Create alert only when status changes
        if (!"DOWN".equals(previousStatus)
                && "DOWN".equals(saved.getStatus())) {

            createAlert(saved, "DOWN");

        } else if ("DOWN".equals(previousStatus)
                && "UP".equals(saved.getStatus())) {

            createAlert(saved, "RECOVERY");
        }

        return saved;
    }

    private void createAlert(
            MonitoredApplication application,
            String alertType) {

        ApplicationAlert alert = new ApplicationAlert();

        alert.setApplicationId(application.getId());
        alert.setApplicationName(application.getApplicationName());
        alert.setApplicationUrl(application.getApplicationUrl());
        alert.setAlertType(alertType);

        String severity
                = "DOWN".equals(alertType) ? "CRITICAL" : "INFO";

        alert.setSeverity(severity);

        alert.setMessage(
                application.getApplicationName()
                + " is " + alertType
                + ". URL: " + application.getApplicationUrl()
                + ". HTTP Status: " + application.getHttpStatusCode()
                + ". Error: " + application.getErrorMessage());

        // Generate AI analysis for DOWN alerts
        if ("DOWN".equals(alertType)) {
            if (aiService != null) {
                try {
                    String details
                            = "Application: "
                            + application.getApplicationName()
                            + ", URL: " + application.getApplicationUrl()
                            + ", Environment: " + application.getEnvironment()
                            + ", HTTP Status: "
                            + application.getHttpStatusCode()
                            + ", Response Time: "
                            + application.getResponseTime()
                            + " ms, Error: "
                            + application.getErrorMessage();

                    String analysis = aiService.analyzeAlert(
                            "APPLICATION_DOWN",
                            application.getApplicationName(),
                            details);

                    alert.setAiAnalysis(analysis);

                } catch (Exception e) {
                    alert.setAiAnalysis(
                            "AI analysis unavailable: " + e.getMessage());
                }
            } else {
                alert.setAiAnalysis(
                        "AI analysis unavailable: Ollama not configured. Set OLLAMA_BASE_URL to enable AI analysis.");
            }
        }

        alertRepository.save(alert);
    }
}
