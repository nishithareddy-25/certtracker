package com.certtracker.controller;

import com.certtracker.service.EndpointSystemMetricsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/endpoints")
public class EndpointSystemMetricsController {

    private final EndpointSystemMetricsService metricsService;

    public EndpointSystemMetricsController(
            EndpointSystemMetricsService metricsService) {
        this.metricsService = metricsService;
    }

    @GetMapping("/system-metrics")
    public Map<String, Object> getSystemMetrics() {
        return metricsService.getSystemMetrics();
    }
}
