package com.certtracker.controller;

import com.certtracker.service.EmailNotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/email")
@CrossOrigin(origins = "*")
public class EmailTestController {

    @Autowired
    private EmailNotificationService emailService;

    @GetMapping("/test")
    public String testEmail(@RequestParam String to) {

        emailService.sendEmail(
                to,
                "Certificate Monitoring Test",
                "Email notification system is working successfully!"
        );

        return "Test email sent successfully!";
    }
}
