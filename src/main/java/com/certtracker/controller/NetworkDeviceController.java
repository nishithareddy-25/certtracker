package com.certtracker.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import com.certtracker.entity.NetworkDevice;
import com.certtracker.service.NetworkDeviceService;

@RestController
@RequestMapping("/api/network-devices")
@CrossOrigin("*")
public class NetworkDeviceController {

    @Autowired
    private NetworkDeviceService service;

    // Get all devices
    @GetMapping
    public List<NetworkDevice> getAllDevices() {
        return service.getAllDevices();
    }

    // Add device
    @PostMapping
    public NetworkDevice saveDevice(
            @RequestBody NetworkDevice device) {

        return service.saveDevice(device);
    }

    // Update device
    @PutMapping("/{id}")
    public NetworkDevice updateDevice(
            @PathVariable Long id,
            @RequestBody NetworkDevice device) {

        return service.updateDevice(id, device);
    }

    // Check device
    @PostMapping("/{id}/check")
    public NetworkDevice checkDevice(@PathVariable Long id) {
        return service.checkDevice(id);
    }

    // Delete device
    @DeleteMapping("/{id}")
    public String deleteDevice(@PathVariable Long id) {

        service.deleteDevice(id);

        return "Network device deleted successfully";
    }
}
