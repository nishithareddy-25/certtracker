package com.certtracker.service;

import com.certtracker.dto.CommonAlertResponse;
import com.certtracker.entity.*;

import com.certtracker.repository.NetworkAlertRepository;
import com.certtracker.repository.WebsiteAlertRepository;
import com.certtracker.repository.ServerAlertRepository;
import com.certtracker.repository.EndpointAlertRepository;
import com.certtracker.repository.ApplicationAlertRepository;
import com.certtracker.repository.ApiAlertRepository;
import com.certtracker.repository.CertificateAlertRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class CommonAlertService {

    private final NetworkAlertRepository networkRepository;
    private final CertificateAlertRepository certificateRepository;
    private final WebsiteAlertRepository websiteRepository;
    private final ServerAlertRepository serverRepository;
    private final EndpointAlertRepository endpointRepository;
    private final ApplicationAlertRepository applicationRepository;
    private final ApiAlertRepository apiRepository;

    public CommonAlertService(
            NetworkAlertRepository networkRepository,
            CertificateAlertRepository certificateRepository,
            WebsiteAlertRepository websiteRepository,
            ServerAlertRepository serverRepository,
            EndpointAlertRepository endpointRepository,
            ApplicationAlertRepository applicationRepository,
            ApiAlertRepository apiRepository) {

        this.networkRepository = networkRepository;
        this.certificateRepository = certificateRepository;
        this.websiteRepository = websiteRepository;
        this.serverRepository = serverRepository;
        this.endpointRepository = endpointRepository;
        this.applicationRepository = applicationRepository;
        this.apiRepository = apiRepository;
    }

    // GET ALL ALERTS
    public List<CommonAlertResponse> getAllAlerts(
            String module,
            String severity,
            Boolean acknowledged) {

        List<CommonAlertResponse> alerts = new ArrayList<>();

        String selectedModule = module == null
                ? "ALL" : module.trim().toUpperCase();

        if (selectedModule.equals("ALL") || selectedModule.equals("NETWORK")) {
            networkRepository.findAll().forEach(a
                    -> alerts.add(new CommonAlertResponse(
                            "NETWORK", a.getId(), a.getDeviceId(),
                            a.getDeviceName(), a.getIpAddress(),
                            a.getAlertType(), getSeverity(null, a.getAlertType()),
                            a.getMessage(), a.getAiAnalysis(),
                            a.isAcknowledged(), a.isRead(),
                            a.getCreatedAt(), a.getAcknowledgedAt()
                    ))
            );
        }

        if (selectedModule.equals("ALL") || selectedModule.equals("CERTIFICATE")) {
            certificateRepository.findAll().forEach(a
                    -> alerts.add(new CommonAlertResponse(
                            "CERTIFICATE", a.getId(), a.getCertificateId(),
                            a.getCertificateName(), null,
                            a.getAlertLevel(), getCertificateSeverity(a),
                            a.getMessage(), a.getAiAnalysis(),
                            a.isAcknowledged(), a.isRead(),
                            a.getCreatedAt(), a.getAcknowledgedAt()
                    ))
            );
        }

        if (selectedModule.equals("ALL") || selectedModule.equals("WEBSITE")) {
            websiteRepository.findAll().forEach(a
                    -> alerts.add(new CommonAlertResponse(
                            "WEBSITE", a.getId(), a.getWebsiteId(),
                            a.getWebsiteName(), a.getUrl(),
                            a.getAlertType(), getSeverity(null, a.getAlertType()),
                            a.getMessage(), a.getAiAnalysis(),
                            a.isAcknowledged(), a.isRead(),
                            a.getCreatedAt(), a.getAcknowledgedAt()
                    ))
            );
        }

        if (selectedModule.equals("ALL") || selectedModule.equals("SERVER")) {
            serverRepository.findAll().forEach(a
                    -> alerts.add(new CommonAlertResponse(
                            "SERVER", a.getId(), a.getServerId(),
                            a.getServerName(), a.getInstanceId(),
                            a.getAlertType(), getSeverity(a.getSeverity(), a.getAlertType()),
                            a.getMessage(), a.getAiAnalysis(),
                            a.isAcknowledged(), a.isRead(),
                            a.getCreatedAt(), a.getAcknowledgedAt()
                    ))
            );
        }

        if (selectedModule.equals("ALL") || selectedModule.equals("ENDPOINT")) {
            endpointRepository.findAll().forEach(a
                    -> alerts.add(new CommonAlertResponse(
                            "ENDPOINT", a.getId(), a.getDeviceId(),
                            a.getDeviceName(), null,
                            a.getAlertType(), getSeverity(a.getSeverity(), a.getAlertType()),
                            a.getMessage(), a.getAiAnalysis(),
                            a.isAcknowledged(), a.isRead(),
                            a.getCreatedAt(), a.getAcknowledgedAt()
                    ))
            );
        }

        if (selectedModule.equals("ALL") || selectedModule.equals("APPLICATION")) {
            applicationRepository.findAll().forEach(a
                    -> alerts.add(new CommonAlertResponse(
                            "APPLICATION", a.getId(), a.getApplicationId(),
                            a.getApplicationName(), a.getApplicationUrl(),
                            a.getAlertType(), getSeverity(a.getSeverity(), a.getAlertType()),
                            a.getMessage(), a.getAiAnalysis(),
                            a.isAcknowledged(), a.isRead(),
                            a.getCreatedAt(), a.getAcknowledgedAt()
                    ))
            );
        }

        if (selectedModule.equals("ALL") || selectedModule.equals("API")) {
            apiRepository.findAll().forEach(a
                    -> alerts.add(new CommonAlertResponse(
                            "API", a.getId(), a.getApiId(),
                            a.getApiName(), a.getApiUrl(),
                            a.getAlertType(), getSeverity(a.getSeverity(), a.getAlertType()),
                            a.getMessage(), a.getAiAnalysis(),
                            a.isAcknowledged(), a.isRead(),
                            a.getCreatedAt(), a.getAcknowledgedAt()
                    ))
            );
        }

        if (!List.of(
                "ALL", "NETWORK", "CERTIFICATE", "WEBSITE",
                "SERVER", "ENDPOINT", "APPLICATION", "API"
        ).contains(selectedModule)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Invalid module name");
        }

        return alerts.stream()
                .filter(a -> severity == null
                        || a.severity().equalsIgnoreCase(severity))
                .filter(a -> acknowledged == null
                        || a.acknowledged() == acknowledged)
                .sorted(Comparator.comparing(
                        CommonAlertResponse::createdAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .collect(Collectors.toList());
    }

    // GET SEVERITY
    private String getSeverity(String severity, String alertType) {

        if (severity != null && !severity.isBlank()) {
            return severity.toUpperCase();
        }

        if (alertType == null) {
            return "WARNING";
        }

        if (alertType.equalsIgnoreCase("DOWN")) {
            return "CRITICAL";
        }

        if (alertType.equalsIgnoreCase("RECOVERY")) {
            return "INFO";
        }

        return "WARNING";
    }

    // GET CERTIFICATE SEVERITY
    private String getCertificateSeverity(CertificateAlert alert) {

        if (alert.getAlertLevel() != null
                && alert.getAlertLevel().toUpperCase().contains("EXPIRED")) {
            return "CRITICAL";
        }

        if (alert.getDaysRemaining() != null
                && alert.getDaysRemaining() <= 1) {
            return "CRITICAL";
        }

        return "WARNING";
    }

    // MARK SINGLE ALERT AS READ
    @Transactional
    public CommonAlertResponse markAlertAsRead(String module, Long id) {

        String selectedModule = module.toUpperCase();

        switch (selectedModule) {

            case "NETWORK" -> {
                NetworkAlert a = networkRepository.findById(id)
                        .orElseThrow(() -> notFound());
                a.setRead(true);
                networkRepository.save(a);
            }

            case "CERTIFICATE" -> {
                CertificateAlert a = certificateRepository.findById(id)
                        .orElseThrow(() -> notFound());
                a.setRead(true);
                certificateRepository.save(a);
            }

            case "WEBSITE" -> {
                WebsiteAlert a = websiteRepository.findById(id)
                        .orElseThrow(() -> notFound());
                a.setRead(true);
                websiteRepository.save(a);
            }

            case "SERVER" -> {
                ServerAlert a = serverRepository.findById(id)
                        .orElseThrow(() -> notFound());
                a.setRead(true);
                serverRepository.save(a);
            }

            case "ENDPOINT" -> {
                EndpointAlert a = endpointRepository.findById(id)
                        .orElseThrow(() -> notFound());
                a.setRead(true);
                endpointRepository.save(a);
            }

            case "APPLICATION" -> {
                ApplicationAlert a = applicationRepository.findById(id)
                        .orElseThrow(() -> notFound());
                a.setRead(true);
                applicationRepository.save(a);
            }

            case "API" -> {
                ApiAlert a = apiRepository.findById(id)
                        .orElseThrow(() -> notFound());
                a.setRead(true);
                apiRepository.save(a);
            }

            default ->
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Invalid module name");
        }

        return getAllAlerts(selectedModule, null, null)
                .stream()
                .filter(a -> a.alertId().equals(id))
                .findFirst()
                .orElseThrow(() -> notFound());
    }

    // MARK ALL ALERTS AS READ
    @Transactional
    public void markAllAlertsAsRead(String module) {

        String selectedModule = module == null
                ? "ALL" : module.trim().toUpperCase();

        if (!List.of(
                "ALL", "NETWORK", "CERTIFICATE", "WEBSITE",
                "SERVER", "ENDPOINT", "APPLICATION", "API"
        ).contains(selectedModule)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Invalid module name");
        }

        if (selectedModule.equals("ALL") || selectedModule.equals("NETWORK")) {
            var alerts = networkRepository.findAll();
            alerts.forEach(a -> a.setRead(true));
            networkRepository.saveAll(alerts);
        }

        if (selectedModule.equals("ALL") || selectedModule.equals("CERTIFICATE")) {
            var alerts = certificateRepository.findAll();
            alerts.forEach(a -> a.setRead(true));
            certificateRepository.saveAll(alerts);
        }

        if (selectedModule.equals("ALL") || selectedModule.equals("WEBSITE")) {
            var alerts = websiteRepository.findAll();
            alerts.forEach(a -> a.setRead(true));
            websiteRepository.saveAll(alerts);
        }

        if (selectedModule.equals("ALL") || selectedModule.equals("SERVER")) {
            var alerts = serverRepository.findAll();
            alerts.forEach(a -> a.setRead(true));
            serverRepository.saveAll(alerts);
        }

        if (selectedModule.equals("ALL") || selectedModule.equals("ENDPOINT")) {
            var alerts = endpointRepository.findAll();
            alerts.forEach(a -> a.setRead(true));
            endpointRepository.saveAll(alerts);
        }

        if (selectedModule.equals("ALL") || selectedModule.equals("APPLICATION")) {
            var alerts = applicationRepository.findAll();
            alerts.forEach(a -> a.setRead(true));
            applicationRepository.saveAll(alerts);
        }

        if (selectedModule.equals("ALL") || selectedModule.equals("API")) {
            var alerts = apiRepository.findAll();
            alerts.forEach(a -> a.setRead(true));
            apiRepository.saveAll(alerts);
        }
    }

    // ACKNOWLEDGE ALERT
    @Transactional
    public CommonAlertResponse acknowledgeAlert(String module, Long id) {

        String selectedModule = module.toUpperCase();
        LocalDateTime now = LocalDateTime.now();

        switch (selectedModule) {

            case "NETWORK" -> {
                NetworkAlert a = networkRepository.findById(id)
                        .orElseThrow(() -> notFound());
                a.setAcknowledged(true);
                a.setAcknowledgedAt(now);
                networkRepository.save(a);
            }

            case "CERTIFICATE" -> {
                CertificateAlert a = certificateRepository.findById(id)
                        .orElseThrow(() -> notFound());
                a.setAcknowledged(true);
                a.setAcknowledgedAt(now);
                a.setStatus("ACKNOWLEDGED");
                certificateRepository.save(a);
            }

            case "WEBSITE" -> {
                WebsiteAlert a = websiteRepository.findById(id)
                        .orElseThrow(() -> notFound());
                a.setAcknowledged(true);
                a.setAcknowledgedAt(now);
                websiteRepository.save(a);
            }

            case "SERVER" -> {
                ServerAlert a = serverRepository.findById(id)
                        .orElseThrow(() -> notFound());
                a.setAcknowledged(true);
                a.setAcknowledgedAt(now);
                serverRepository.save(a);
            }

            case "ENDPOINT" -> {
                EndpointAlert a = endpointRepository.findById(id)
                        .orElseThrow(() -> notFound());
                a.setAcknowledged(true);
                a.setAcknowledgedAt(now);
                endpointRepository.save(a);
            }

            case "APPLICATION" -> {
                ApplicationAlert a = applicationRepository.findById(id)
                        .orElseThrow(() -> notFound());
                a.setAcknowledged(true);
                a.setAcknowledgedAt(now);
                applicationRepository.save(a);
            }

            case "API" -> {
                ApiAlert a = apiRepository.findById(id)
                        .orElseThrow(() -> notFound());
                a.setAcknowledged(true);
                a.setAcknowledgedAt(now);
                apiRepository.save(a);
            }

            default ->
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Invalid module name");
        }

        return getAllAlerts(selectedModule, null, null)
                .stream()
                .filter(a -> a.alertId().equals(id))
                .findFirst()
                .orElseThrow(() -> notFound());
    }

    // ALERT NOT FOUND
    private ResponseStatusException notFound() {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Alert not found");
    }
}
