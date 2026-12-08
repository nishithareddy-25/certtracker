package com.certtracker.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.certtracker.entity.NetworkDevice;
import com.certtracker.repository.NetworkDeviceRepository;

@RestController
@RequestMapping("/api/monitoring/network")
@CrossOrigin(origins = "*")
public class NetworkSummaryController {

    private final NetworkDeviceRepository repository;

    public NetworkSummaryController(NetworkDeviceRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/summary")
    public Map<String, Object> getNetworkSummary() {

        List<NetworkDevice> devices = repository.findAll();

        int healthy = 0;
        int warning = 0;
        int critical = 0;
        int unknown = 0;

        for (NetworkDevice device : devices) {

            String status = device.getStatus();

            if (status == null) {
                unknown++;
            } else if (status.equalsIgnoreCase("UP")
                    || status.equalsIgnoreCase("NORMAL")
                    || status.equalsIgnoreCase("HEALTHY")
                    || status.equalsIgnoreCase("ONLINE")) {
                healthy++;
            } else if (status.equalsIgnoreCase("WARNING")) {
                warning++;
            } else if (status.equalsIgnoreCase("DOWN")
                    || status.equalsIgnoreCase("CRITICAL")
                    || status.equalsIgnoreCase("OFFLINE")) {
                critical++;
            } else {
                unknown++;
            }
        }

        Map<String, Object> result = new HashMap<>();

        result.put("totalDevices", devices.size());
        result.put("healthy", healthy);
        result.put("warning", warning);
        result.put("critical", critical);
        result.put("unknown", unknown);

        return result;
    }
}
