package com.certtracker.controller;

import com.certtracker.entity.MonitoredApi;
import com.certtracker.service.ApiMonitoringService;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/monitored-apis")
@CrossOrigin(origins = "*")
public class ApiMonitoringController {

    private final ApiMonitoringService monitoringService;

    public ApiMonitoringController(
            ApiMonitoringService monitoringService) {
        this.monitoringService = monitoringService;
    }

    @GetMapping
    public List<MonitoredApi> getAllApis() {
        return monitoringService.getAllApis();
    }

    @GetMapping("/{id}")
    public MonitoredApi getApiById(@PathVariable Long id) {
        return monitoringService.getApiById(id);
    }

    @PostMapping
    public MonitoredApi addApi(@RequestBody MonitoredApi api) {
        return monitoringService.addApi(api);
    }

    @PutMapping("/{id}")
    public MonitoredApi updateApi(
            @PathVariable Long id,
            @RequestBody MonitoredApi api) {

        return monitoringService.updateApi(id, api);
    }

    @PostMapping("/{id}/check")
    public MonitoredApi checkApi(@PathVariable Long id) {
        return monitoringService.checkManually(id);
    }
}
