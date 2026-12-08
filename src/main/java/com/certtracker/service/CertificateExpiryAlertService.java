package com.certtracker.service;

import com.certtracker.entity.Certificate;
import com.certtracker.entity.CertificateAlert;
import com.certtracker.certtracker.repository.UniversalCertificateRepository;
import com.certtracker.repository.CertificateAlertRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.CompletableFuture;

@Service
public class CertificateExpiryAlertService {

    @Autowired
    private UniversalCertificateRepository certificateRepository;

    @Autowired
    private CertificateAlertRepository alertRepository;

    @Autowired
    private EmailNotificationService emailService;

    @Autowired
    private AIService aiService;

    // Generate AI analysis safely
    private String generateAIAnalysis(
            String alertLevel,
            String certificateName,
            String details) {

        try {
            String analysis = aiService.analyzeAlert(
                    "CERTIFICATE EXPIRY - " + alertLevel,
                    certificateName,
                    details
            );

            return analysis != null && !analysis.isBlank()
                    ? analysis
                    : "AI analysis unavailable.";

        } catch (Exception e) {
            System.out.println(
                    "AI ANALYSIS FAILED: " + e.getMessage()
            );

            return "AI analysis unavailable. Please check manually.";
        }
    }

    // Update old alerts that do not have AI analysis
    public void updateMissingAIAnalyses() {

        List<CertificateAlert> alerts = alertRepository.findAll();

        System.out.println("OLD CERTIFICATE AI ANALYSIS CHECK STARTED");

        for (CertificateAlert alert : alerts) {

            try {
                if (alert.getAiAnalysis() != null
                        && !alert.getAiAnalysis().isBlank()) {
                    continue;
                }

                if (alert.getCertificateId() == null) {
                    continue;
                }

                Certificate certificate = certificateRepository
                        .findById(alert.getCertificateId())
                        .orElse(null);

                if (certificate == null) {
                    continue;
                }

                String details
                        = "Expiry date: " + alert.getExpiryDate()
                        + "\nDays remaining: " + alert.getDaysRemaining()
                        + "\nAlert level: " + alert.getAlertLevel()
                        + "\nCertificate issuer: " + certificate.getIssuer();

                String analysis = generateAIAnalysis(
                        alert.getAlertLevel(),
                        alert.getCertificateName(),
                        details
                );

                if (analysis.startsWith("AI analysis unavailable")) {
                    continue;
                }

                alert.setAiAnalysis(analysis);
                alertRepository.save(alert);

                System.out.println(
                        "OLD ALERT AI ANALYSIS UPDATED: " + alert.getId()
                );

            } catch (Exception e) {
                System.out.println(
                        "OLD ALERT AI UPDATE ERROR: " + e.getMessage()
                );
            }
        }

        System.out.println("OLD CERTIFICATE AI ANALYSIS CHECK COMPLETED");
    }

    // Check when application starts without blocking startup
    @EventListener(ApplicationReadyEvent.class)
    public void checkOnStartup() {
        CompletableFuture.runAsync(() -> {
            updateMissingAIAnalyses();
            checkCertificateExpiry();
        });
    }

    // Daily expiry check at 9 AM
    @Scheduled(cron = "0 0 9 * * *", zone = "Asia/Kolkata")
    public void scheduledExpiryCheck() {
        checkCertificateExpiry();
    }

    // Normal expiry reminders and AI analysis
    public void checkCertificateExpiry() {

        List<Certificate> certificates = certificateRepository.findAll();

        System.out.println("CERTIFICATE EXPIRY CHECK STARTED");

        LocalDate today = LocalDate.now();

        for (Certificate certificate : certificates) {

            try {
                if (certificate.getExpiryDate() == null
                        || certificate.getExpiryDate().isBlank()) {
                    continue;
                }

                LocalDate expiryDate
                        = LocalDate.parse(certificate.getExpiryDate());

                long daysRemaining
                        = ChronoUnit.DAYS.between(today, expiryDate);

                String reminderLevel = null;
                String subject = null;
                String message = null;

                if (daysRemaining > 15 && daysRemaining <= 30) {

                    reminderLevel = "WARNING_30_DAYS";
                    subject = "Certificate Expiry Reminder - " + daysRemaining + " Days";

                    message = "Your certificate "
                            + certificate.getCertificateName()
                            + " will expire in " + daysRemaining + " days.";

                } else if (daysRemaining > 7 && daysRemaining <= 15) {

                    reminderLevel = "REMINDER_15_DAYS";
                    subject = "Certificate Expiry Reminder - " + daysRemaining + " Days";

                    message = "Your certificate "
                            + certificate.getCertificateName()
                            + " will expire in " + daysRemaining + " days. Please plan renewal.";

                } else if (daysRemaining >= 6 && daysRemaining <= 7) {

                    reminderLevel = "REMINDER_7_DAYS";
                    subject = "Urgent Certificate Expiry Reminder - " + daysRemaining + " Days";

                    message = "Your certificate "
                            + certificate.getCertificateName()
                            + " will expire in " + daysRemaining + " days. Please renew it immediately.";

                } else if (daysRemaining >= 1 && daysRemaining <= 5) {

                    reminderLevel = "DAILY_" + daysRemaining + "_DAYS";
                    subject = "Urgent Certificate Expiry Alert";

                    message = "Your certificate "
                            + certificate.getCertificateName()
                            + " will expire in "
                            + daysRemaining
                            + " day(s). Please renew it immediately.";

                } else if (daysRemaining < 0) {

                    reminderLevel = "EXPIRED";
                    subject = "Certificate Expired";

                    message = "Your certificate "
                            + certificate.getCertificateName()
                            + " has expired. Please renew it immediately.";
                }

                if (reminderLevel == null) {
                    continue;
                }

                boolean alreadyExists
                        = alertRepository
                                .existsByCertificateIdAndAlertLevelAndExpiryDate(
                                        certificate.getId(),
                                        reminderLevel,
                                        expiryDate
                                );

                if (alreadyExists) {
                    continue;
                }

                String details
                        = "Expiry date: " + expiryDate
                        + "\nDays remaining: " + daysRemaining
                        + "\nAlert level: " + reminderLevel
                        + "\nCertificate issuer: " + certificate.getIssuer();

                String aiAnalysis = generateAIAnalysis(
                        reminderLevel,
                        certificate.getCertificateName(),
                        details
                );

                CertificateAlert alert = new CertificateAlert();

                alert.setCertificateId(certificate.getId());
                alert.setCertificateName(certificate.getCertificateName());
                alert.setAlertLevel(reminderLevel);
                alert.setDaysRemaining(daysRemaining);
                alert.setExpiryDate(expiryDate);
                alert.setMessage(message);

                alert.setAiAnalysis(
                        aiAnalysis.startsWith("AI analysis unavailable")
                        ? null : aiAnalysis
                );

                alert.setStatus("NEW");
                alert.setLastNotificationAt(LocalDateTime.now());

                // Persist alert before sending email so SMTP failures never drop alerts
                alertRepository.save(alert);

                System.out.println("ALERT SAVED: " + reminderLevel);

                String userEmail = certificate.getUserEmail();
                if (userEmail == null || userEmail.isBlank()) {
                    System.out.println(
                            "USER EMAIL NOT FOUND FOR: "
                            + certificate.getCertificateName()
                    );
                    continue;
                }

                try {
                    emailService.sendEmail(
                            userEmail,
                            subject,
                            message + "\n\nAI Analysis:\n" + aiAnalysis
                    );
                } catch (Exception mailEx) {
                    System.out.println("EMAIL DELIVERY FAILED (ALERT RETAINED): " + mailEx.getMessage());
                }

            } catch (Exception e) {

                System.out.println(
                        "Unable to process certificate: "
                        + certificate.getCertificateName()
                        + " | Error: " + e.getMessage()
                );
            }
        }

        System.out.println("CERTIFICATE EXPIRY CHECK COMPLETED");
    }

    // Existing hourly email reminder
    @Scheduled(cron = "0 0 * * * *", zone = "Asia/Kolkata")
    public void sendHourlyRenewalReminders() {

        List<Certificate> certificates = certificateRepository.findAll();

        System.out.println("HOURLY REMINDER CHECK STARTED");

        for (Certificate certificate : certificates) {

            try {
                if (certificate.getExpiryDate() == null
                        || certificate.getExpiryDate().isBlank()) {
                    continue;
                }

                LocalDate expiryDate
                        = LocalDate.parse(certificate.getExpiryDate());

                long daysRemaining
                        = ChronoUnit.DAYS.between(LocalDate.now(), expiryDate);

                if (daysRemaining > 1) {
                    continue;
                }

                var alertOptional
                        = alertRepository
                                .findFirstByCertificateIdAndExpiryDateOrderByCreatedAtDesc(
                                        certificate.getId(),
                                        expiryDate
                                );

                if (alertOptional.isEmpty()) {
                    continue;
                }

                CertificateAlert alert = alertOptional.get();

                if ("RENEWED".equalsIgnoreCase(alert.getRenewalStatus())) {
                    continue;
                }

                if (alert.isAcknowledged()) {
                    continue;
                }

                LocalDateTime now = LocalDateTime.now();

                if (alert.getLastNotificationAt() != null) {

                    long minutesPassed
                            = Duration.between(
                                    alert.getLastNotificationAt(),
                                    now
                            ).toMinutes();

                    if (minutesPassed < 60) {
                        continue;
                    }
                }

                String userEmail = certificate.getUserEmail();

                if (userEmail == null || userEmail.isBlank()) {
                    continue;
                }

                String message
                        = "Your certificate "
                        + certificate.getCertificateName()
                        + " is still pending renewal.\n"
                        + "Expiry date: " + expiryDate
                        + "\nPlease renew and verify it immediately.";

                emailService.sendEmail(
                        userEmail,
                        "URGENT: Certificate Renewal Pending",
                        message
                );

                alert.setLastNotificationAt(now);
                alertRepository.save(alert);

                System.out.println(
                        "HOURLY REMINDER SENT TO: " + userEmail
                );

            } catch (Exception e) {

                System.out.println(
                        "Hourly reminder error: " + e.getMessage()
                );
            }
        }

        System.out.println("HOURLY REMINDER CHECK COMPLETED");
    }

    // Critical alert when only 6 hours remain
    @Scheduled(fixedRate = 60000)
    public void checkSixHourCriticalAlerts() {

        List<Certificate> certificates = certificateRepository.findAll();

        LocalDateTime now = LocalDateTime.now();

        System.out.println("6-HOUR CRITICAL ALERT CHECK STARTED");

        for (Certificate certificate : certificates) {

            try {
                LocalDateTime expiryDateTime
                        = certificate.getExpiryDateTime();

                if (expiryDateTime == null) {
                    continue;
                }

                long minutesRemaining
                        = Duration.between(now, expiryDateTime).toMinutes();

                if (minutesRemaining <= 0 || minutesRemaining > 360) {
                    continue;
                }

                if (certificate.getExpiryDate() == null
                        || certificate.getExpiryDate().isBlank()) {
                    continue;
                }

                LocalDate expiryDate
                        = LocalDate.parse(certificate.getExpiryDate());

                CertificateAlert criticalAlert = null;

                List<CertificateAlert> certAlerts = alertRepository.findByCertificateId(certificate.getId());

                for (CertificateAlert existingAlert : certAlerts) {

                    if ("CRITICAL_6_HOURS".equals(
                                    existingAlert.getAlertLevel())
                            && expiryDate.equals(
                                    existingAlert.getExpiryDate())) {

                        criticalAlert = existingAlert;
                        break;
                    }
                }

                // Create alert if it does not exist
                if (criticalAlert == null) {

                    criticalAlert = new CertificateAlert();

                    criticalAlert.setCertificateId(certificate.getId());
                    criticalAlert.setCertificateName(
                            certificate.getCertificateName()
                    );
                    criticalAlert.setAlertLevel("CRITICAL_6_HOURS");
                    criticalAlert.setDaysRemaining(0L);
                    criticalAlert.setExpiryDate(expiryDate);

                    String criticalMessage
                            = "CRITICAL: Certificate "
                            + certificate.getCertificateName()
                            + " will expire within 6 hours. "
                            + "Please renew immediately.";

                    criticalAlert.setMessage(criticalMessage);
                    criticalAlert.setStatus("NEW");

                    String details
                            = "Expiry date and time: " + expiryDateTime
                            + "\nMinutes remaining: " + minutesRemaining
                            + "\nAlert level: CRITICAL_6_HOURS"
                            + "\nCertificate issuer: "
                            + certificate.getIssuer();

                    String aiAnalysis = generateAIAnalysis(
                            "CRITICAL_6_HOURS",
                            certificate.getCertificateName(),
                            details
                    );

                    criticalAlert.setAiAnalysis(
                            aiAnalysis.startsWith("AI analysis unavailable")
                            ? null : aiAnalysis
                    );

                    criticalAlert = alertRepository.save(criticalAlert);

                    System.out.println(
                            "6-HOUR CRITICAL ALERT CREATED: "
                            + certificate.getCertificateName()
                    );
                }

                if (criticalAlert.isAcknowledged()) {
                    continue;
                }

                if ("RENEWED".equalsIgnoreCase(
                        criticalAlert.getRenewalStatus())) {
                    continue;
                }

                if (criticalAlert.getLastNotificationAt() != null) {

                    long minutesPassed
                            = Duration.between(
                                    criticalAlert.getLastNotificationAt(),
                                    now
                            ).toMinutes();

                    if (minutesPassed < 60) {
                        continue;
                    }
                }

                String userEmail = certificate.getUserEmail();

                if (userEmail == null || userEmail.isBlank()) {

                    System.out.println(
                            "USER EMAIL NOT FOUND FOR CRITICAL ALERT: "
                            + certificate.getCertificateName()
                    );

                    criticalAlert.setLastNotificationAt(now);
                    alertRepository.save(criticalAlert);

                    continue;
                }

                String message
                        = "CRITICAL CERTIFICATE EXPIRY ALERT!\n\n"
                        + "Certificate: "
                        + certificate.getCertificateName()
                        + "\nTime remaining: "
                        + minutesRemaining + " minutes"
                        + "\nExpiry date and time: "
                        + expiryDateTime
                        + "\n\nPlease renew your certificate immediately."
                        + "\n\nAI Analysis:\n"
                        + criticalAlert.getAiAnalysis();

                try {
                    emailService.sendEmail(
                            userEmail,
                            "CRITICAL: Certificate Expiring Within 6 Hours",
                            message
                    );
                    System.out.println(
                            "6-HOUR CRITICAL EMAIL SENT TO: " + userEmail
                    );
                } catch (Exception mailEx) {
                    System.out.println("6-HOUR CRITICAL EMAIL FAILED: " + mailEx.getMessage());
                }

                criticalAlert.setLastNotificationAt(now);
                alertRepository.save(criticalAlert);

            } catch (Exception e) {

                System.out.println(
                        "6-HOUR ALERT ERROR FOR "
                        + certificate.getCertificateName()
                        + " | " + e.getMessage()
                );
            }
        }

        System.out.println("6-HOUR CRITICAL ALERT CHECK COMPLETED");
    }
}
