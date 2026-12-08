package com.certtracker.controller;

import com.certtracker.entity.EndpointDevice;
import com.certtracker.service.EndpointMonitoringService;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/endpoints")
@CrossOrigin("*")
public class EndpointMonitoringController {

    private final EndpointMonitoringService service;

    public EndpointMonitoringController(
            EndpointMonitoringService service) {
        this.service = service;
    }

    // Get all endpoint devices
    @GetMapping
    public List<EndpointDevice> getAllDevices() {
        return service.getAllDevices();
    }

    // Add endpoint device
    @PostMapping
    public EndpointDevice addDevice(
            @RequestBody EndpointDevice device) {
        return service.addDevice(device);
    }

    // Get endpoint device by ID
    @GetMapping("/{id}")
    public EndpointDevice getDeviceById(
            @PathVariable Long id) {
        return service.getDeviceById(id);
    }

    // Update endpoint device
    @PutMapping("/{id}")
    public EndpointDevice updateDevice(
            @PathVariable Long id,
            @RequestBody EndpointDevice device) {
        return service.updateDevice(id, device);
    }

    // Delete endpoint device
    @DeleteMapping("/{id}")
    public String deleteDevice(@PathVariable Long id) {
        service.deleteDevice(id);
        return "Endpoint device deleted successfully";
    }
}
