package com.certtracker.service;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.certtracker.repository.WebsiteRepository;
import com.certtracker.repository.NetworkDeviceRepository;
import com.certtracker.repository.ServerMetricRepository;
import com.certtracker.repository.EndpointDeviceRepository;
import com.certtracker.repository.MonitoredApplicationRepository;
import com.certtracker.repository.MonitoredApiRepository;

@Service
public class DashboardService {

    private final WebsiteRepository websiteRepository;
    private final NetworkDeviceRepository networkDeviceRepository;
    private final ServerMetricRepository serverMetricRepository;
    private final EndpointDeviceRepository endpointDeviceRepository;
    private final MonitoredApplicationRepository applicationRepository;
    private final MonitoredApiRepository apiRepository;

    public DashboardService(
            WebsiteRepository websiteRepository,
            NetworkDeviceRepository networkDeviceRepository,
            ServerMetricRepository serverMetricRepository,
            EndpointDeviceRepository endpointDeviceRepository,
            MonitoredApplicationRepository applicationRepository,
            MonitoredApiRepository apiRepository) {

        this.websiteRepository = websiteRepository;
        this.networkDeviceRepository = networkDeviceRepository;
        this.serverMetricRepository = serverMetricRepository;
        this.endpointDeviceRepository = endpointDeviceRepository;
        this.applicationRepository = applicationRepository;
        this.apiRepository = apiRepository;
    }

    public Map<String, Object> getDashboardSummary() {

        List<?> websites = websiteRepository.findAll();
        List<?> networkDevices = networkDeviceRepository.findAll();
        List<?> servers = serverMetricRepository.findAll();
        List<?> endpoints = endpointDeviceRepository.findAll();
        List<?> applications = applicationRepository.findAll();
        List<?> apis = apiRepository.findAll();

        int healthy = 0;
        int warning = 0;
        int critical = 0;
        int unknown = 0;

        List<List<?>> allResources = List.of(
                websites,
                networkDevices,
                servers,
                endpoints,
                applications,
                apis
        );

        for (List<?> resources : allResources) {
            for (Object resource : resources) {

                String status = getStatus(resource);

                if (status == null) {
                    unknown++;
                    continue;
                }

                status = status.toUpperCase();

                if (status.equals("UP")
                        || status.equals("NORMAL")
                        || status.equals("HEALTHY")
                        || status.equals("ONLINE")
                        || status.equals("AVAILABLE")
                        || status.equals("ACTIVE")
                        || status.equals("CONNECTED")) {

                    healthy++;

                } else if (status.equals("WARNING")
                        || status.equals("DEGRADED")
                        || status.equals("EXPIRING_SOON")) {

                    warning++;

                } else if (status.equals("DOWN")
                        || status.equals("CRITICAL")
                        || status.equals("OFFLINE")
                        || status.equals("FAILED")
                        || status.equals("ERROR")
                        || status.equals("EXPIRED")) {

                    critical++;

                } else {
                    unknown++;
                }
            }
        }

        // Calculate average response time of Applications and APIs
        double totalResponseTime = 0;
        int responseCount = 0;

        List<List<?>> responseResources = List.of(
                applications,
                apis
        );

        for (List<?> resources : responseResources) {
            for (Object resource : resources) {

                Double responseTime = getResponseTime(resource);

                if (responseTime != null && responseTime >= 0) {
                    totalResponseTime += responseTime;
                    responseCount++;
                }
            }
        }

        Object averageResponseTime = responseCount == 0
                ? null
                : Math.round(totalResponseTime / responseCount);

        int totalResources
                = websites.size()
                + networkDevices.size()
                + servers.size()
                + endpoints.size()
                + applications.size()
                + apis.size();

        Map<String, Object> result = new HashMap<>();

        result.put("totalResources", totalResources);
        result.put("healthy", healthy);
        result.put("healthyResources", healthy);
        result.put("warning", warning);
        result.put("critical", critical);
        result.put("unknown", unknown);

        result.put("websites", websites.size());
        result.put("networkDevices", networkDevices.size());
        result.put("servers", servers.size());
        result.put("endpoints", endpoints.size());
        result.put("applications", applications.size());
        result.put("apis", apis.size());

        result.put("averageResponseTime", averageResponseTime);

        return result;
    }

    private String getStatus(Object resource) {
        try {
            Method method = resource.getClass().getMethod("getStatus");
            Object value = method.invoke(resource);

            return value == null ? null : value.toString();

        } catch (Exception e) {
            return null;
        }
    }

    private Double getResponseTime(Object resource) {
        try {
            Method method = resource.getClass().getMethod("getResponseTime");
            Object value = method.invoke(resource);

            if (value instanceof Number) {
                return ((Number) value).doubleValue();
            }

            return null;

        } catch (Exception e) {
            return null;
        }
    }
}
