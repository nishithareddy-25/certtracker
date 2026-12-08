package com.certtracker.controller;

import com.certtracker.dto.CommonAlertResponse;
import com.certtracker.service.CommonAlertService;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/common-alerts")
@CrossOrigin(origins = "*")
public class CommonAlertController {

    private final CommonAlertService commonAlertService;

    public CommonAlertController(CommonAlertService commonAlertService) {
        this.commonAlertService = commonAlertService;
    }

    // GET ALL ALERTS
    @GetMapping
    public List<CommonAlertResponse> getAllAlerts(
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) Boolean acknowledged) {

        return commonAlertService.getAllAlerts(
                module, severity, acknowledged);
    }

    // ACKNOWLEDGE SINGLE ALERT
    @PutMapping("/{module}/{id}/acknowledge")
    public CommonAlertResponse acknowledgeAlert(
            @PathVariable String module,
            @PathVariable Long id) {

        return commonAlertService.acknowledgeAlert(module, id);
    }

    // MARK SINGLE ALERT AS READ
    @PutMapping("/{module}/{id}/read")
    public CommonAlertResponse markAlertAsRead(
            @PathVariable String module,
            @PathVariable Long id) {

        return commonAlertService.markAlertAsRead(module, id);
    }

    // MARK ALL ALERTS AS READ
    @PutMapping("/read-all")
    public String markAllAlertsAsRead(
            @RequestParam(required = false) String module) {

        commonAlertService.markAllAlertsAsRead(module);

        return "Alerts marked as READ successfully";
    }
}
