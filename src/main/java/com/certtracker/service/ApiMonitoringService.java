package com.certtracker.service;

import com.certtracker.entity.ApiAlert;
import com.certtracker.entity.MonitoredApi;
import com.certtracker.repository.ApiAlertRepository;
import com.certtracker.repository.MonitoredApiRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;

import java.util.List;

@Service
public class ApiMonitoringService {

    private final MonitoredApiRepository apiRepository;
    private final ApiAlertRepository alertRepository;
    private final AIService aiService;
    private final MonitoringHistoryService historyService;

    public ApiMonitoringService(
            MonitoredApiRepository apiRepository,
            ApiAlertRepository alertRepository,
            @Autowired(required = false) AIService aiService,
            MonitoringHistoryService historyService) {

        this.apiRepository = apiRepository;
        this.alertRepository = alertRepository;
        this.aiService = aiService;
        this.historyService = historyService;
    }

    public List<MonitoredApi> getAllApis() {
        return apiRepository.findAll();
    }

    public MonitoredApi getApiById(Long id) {
        return apiRepository.findById(id)
                .orElseThrow(()
                        -> new RuntimeException("API not found"));
    }

    public MonitoredApi addApi(MonitoredApi api) {

        if (api.getApiUrl() != null && !api.getApiUrl().isBlank()
                && apiRepository.existsByApiUrlIgnoreCase(api.getApiUrl().trim())) {
            throw new IllegalArgumentException(
                    "An API with URL " + api.getApiUrl() + " already exists");
        }

        api.setStatus("UNKNOWN");
        api.setResponseTime(null);
        api.setHttpStatusCode(null);
        api.setErrorMessage(null);

        return apiRepository.save(api);
    }

    public MonitoredApi updateApi(Long id, MonitoredApi updatedApi) {

        MonitoredApi api = getApiById(id);

        api.setApiName(updatedApi.getApiName());
        api.setApiUrl(updatedApi.getApiUrl());
        api.setRequestMethod(updatedApi.getRequestMethod());
        api.setEnvironment(updatedApi.getEnvironment());

        return apiRepository.save(api);
    }

    public MonitoredApi checkManually(Long id) {

        MonitoredApi api = getApiById(id);

        checkApi(api);

        return api;
    }

    @Scheduled(fixedRate = 60000)
    @Transactional
    public void monitorAllApis() {

        List<MonitoredApi> apis = apiRepository.findAll();

        for (MonitoredApi api : apis) {
            try {
                checkApi(api);
            } catch (Exception e) {
                System.err.println(
                        "API monitoring error: " + e.getMessage());
            }
        }
    }

    private void checkApi(MonitoredApi api) {

        String previousStatus = api.getStatus();

        long startTime = System.currentTimeMillis();

        HttpURLConnection connection = null;

        try {
            URL url = URI.create(api.getApiUrl()).toURL();

            connection = (HttpURLConnection) url.openConnection();

            connection.setRequestMethod(
                    api.getRequestMethod() == null
                    ? "GET"
                    : api.getRequestMethod().toUpperCase());

            connection.setConnectTimeout(10000);
            connection.setReadTimeout(15000);
            connection.setInstanceFollowRedirects(true);

            int statusCode = connection.getResponseCode();

            long endTime = System.currentTimeMillis();

            api.setResponseTime(
                    (int) (endTime - startTime));

            api.setHttpStatusCode(statusCode);

            api.setErrorMessage(null);

            if (statusCode >= 200 && statusCode < 400) {
                api.setStatus("UP");
            } else {
                api.setStatus("DOWN");
                api.setErrorMessage(
                        "HTTP Error: " + statusCode);
            }

        } catch (Exception e) {

            api.setStatus("DOWN");
            api.setHttpStatusCode(0);

            api.setResponseTime(
                    (int) (System.currentTimeMillis() - startTime));

            api.setErrorMessage(e.getMessage());

        } finally {

            if (connection != null) {
                connection.disconnect();
            }
        }

        MonitoredApi savedApi = apiRepository.save(api);

        // Save API monitoring history
        historyService.saveHistory(
                "API",
                savedApi.getId(),
                savedApi.getApiName(),
                savedApi.getStatus(),
                savedApi.getResponseTime()
        );

        if (!"DOWN".equals(previousStatus)
                && "DOWN".equals(savedApi.getStatus())) {

            createAlert(savedApi, "DOWN", "CRITICAL");

        } else if ("DOWN".equals(previousStatus)
                && "UP".equals(savedApi.getStatus())) {

            createAlert(savedApi, "RECOVERY", "INFO");
        }
    }

    private void createAlert(
            MonitoredApi api,
            String alertType,
            String severity) {

        ApiAlert alert = new ApiAlert();

        alert.setApiId(api.getId());
        alert.setApiName(api.getApiName());
        alert.setApiUrl(api.getApiUrl());

        alert.setAlertType(alertType);
        alert.setSeverity(severity);

        String message = api.getApiName()
                + " is " + alertType
                + ". URL: " + api.getApiUrl()
                + ". HTTP Status: " + api.getHttpStatusCode()
                + ". Error: " + api.getErrorMessage();

        alert.setMessage(message);

        if ("DOWN".equals(alertType)) {

            if (aiService != null) {
                try {
                    String details
                            = "API URL: " + api.getApiUrl()
                            + ", HTTP Status: " + api.getHttpStatusCode()
                            + ", Response Time: " + api.getResponseTime()
                            + " ms, Error: " + api.getErrorMessage();

                    String analysis = aiService.analyzeAlert(
                            "API_DOWN",
                            api.getApiName(),
                            details
                    );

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
