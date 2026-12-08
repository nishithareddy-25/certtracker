package com.certtracker.controller;

import com.certtracker.entity.UserAccount;
import com.certtracker.entity.UserSettings;
import com.certtracker.repository.UserAccountRepository;
import com.certtracker.repository.UserSettingsRepository;
import com.certtracker.service.EmailNotificationService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.List;

@RestController
@RequestMapping("/api/settings")
@CrossOrigin(origins = "*")
public class UserSettingsController {

    private final UserAccountRepository userRepository;
    private final UserSettingsRepository settingsRepository;
    private final EmailNotificationService emailService;

    public UserSettingsController(
            UserAccountRepository userRepository,
            UserSettingsRepository settingsRepository,
            EmailNotificationService emailService) {

        this.userRepository = userRepository;
        this.settingsRepository = settingsRepository;
        this.emailService = emailService;
    }

    @GetMapping
    public ResponseEntity<?> getSettings(@RequestParam String email) {

        UserAccount user = userRepository
                .findByEmail(email.trim().toLowerCase())
                .orElse(null);

        if (user == null) {
            return ResponseEntity.status(404)
                    .body(Map.of("message", "User not found."));
        }

        UserSettings settings = settingsRepository
                .findByUser_Id(user.getId())
                .orElse(null);

        if (settings == null) {
            settings = new UserSettings();
            settings.setUser(user);
            settings = settingsRepository.save(settings);
        }

        return ResponseEntity.ok(Map.of(
                "email", user.getEmail(),
                "warningDays", settings.getWarningDays(),
                "collapseDays", settings.getCollapseDays(),
                "enableMailAlerts", settings.isEnableMailAlerts(),
                "enableSmsAlerts", settings.isEnableSmsAlerts()
        ));
    }

    @PutMapping
    public ResponseEntity<?> updateSettings(
            @RequestBody SettingsRequest data) {

        if (data.email == null || data.email.isBlank()
                || data.warningDays == null
                || data.collapseDays == null
                || data.enableMailAlerts == null
                || data.enableSmsAlerts == null) {

            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Please provide all settings."));
        }

        if (!List.of(7, 15, 30, 60).contains(data.warningDays)
                || !List.of(1, 3, 7).contains(data.collapseDays)) {

            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Invalid warning or collapse days."));
        }

        UserAccount user = userRepository
                .findByEmail(data.email.trim().toLowerCase())
                .orElse(null);

        if (user == null) {
            return ResponseEntity.status(404)
                    .body(Map.of("message", "User not found."));
        }

        UserSettings settings = settingsRepository
                .findByUser_Id(user.getId())
                .orElse(null);

        if (settings == null) {
            settings = new UserSettings();
            settings.setUser(user);
        }

        settings.setWarningDays(data.warningDays);
        settings.setCollapseDays(data.collapseDays);
        settings.setEnableMailAlerts(data.enableMailAlerts);
        settings.setEnableSmsAlerts(data.enableSmsAlerts);

        settingsRepository.save(settings);

        return ResponseEntity.ok(Map.of(
                "message", "Settings saved successfully.",
                "email", user.getEmail(),
                "warningDays", settings.getWarningDays(),
                "collapseDays", settings.getCollapseDays(),
                "enableMailAlerts", settings.isEnableMailAlerts(),
                "enableSmsAlerts", settings.isEnableSmsAlerts()
        ));
    }

    // SEND TEST EMAIL
    @PostMapping("/test-email")
    public ResponseEntity<?> sendTestEmail(
            @RequestBody Map<String, String> data) {

        String email = data.get("email");

        if (email == null || email.isBlank()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Email is required."));
        }

        UserAccount user = userRepository
                .findByEmail(email.trim().toLowerCase())
                .orElse(null);

        if (user == null) {
            return ResponseEntity.status(404)
                    .body(Map.of("message", "User not found."));
        }

        try {
            emailService.sendEmail(
                    user.getEmail(),
                    "Unified Monitoring System - Test Alert",
                    "Hello " + user.getName()
                    + ",\n\nThis is a test email from Unified Monitoring System."
                    + "\nYour email notification service is working correctly."
            );

            return ResponseEntity.ok(Map.of(
                    "message", "Test email sent successfully to " + user.getEmail()
            ));

        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                    .body(Map.of(
                            "message", "Email sending failed. Please check email configuration."
                    ));
        }
    }

    public static class SettingsRequest {

        public String email;
        public Integer warningDays;
        public Integer collapseDays;
        public Boolean enableMailAlerts;
        public Boolean enableSmsAlerts;
    }
}
