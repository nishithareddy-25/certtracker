package com.certtracker.service;

import com.certtracker.entity.Certificate;
import com.certtracker.entity.CertificateAlert;
import com.certtracker.certtracker.repository.UniversalCertificateRepository;
import com.certtracker.repository.CertificateAlertRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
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
    private SmsNotificationService smsService;

    @Autowired(required = false)
    private AIService aiService;

    private String generateAIAnalysis(
            String alertLevel,
            String certificateName,
            String details) {

        if (aiService != null) {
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
                System.out.println("AI ANALYSIS FAILED: " + e.getMessage());
                return "AI analysis unavailable. Please check manually.";
            }
        } else {
            return "AI analysis unavailable: Ollama not configured. Set OLLAMA_BASE_URL to enable AI analysis.";
        }
    }

    private String formatPhone(String countryCode, String phone) {
        if (phone == null || phone.isBlank()) {
            return null;
        }
        String cleanPhone = phone.trim();
        if (countryCode != null && !countryCode.isBlank()) {
            String cleanCode = countryCode.trim();
            return cleanPhone.startsWith("+") ? cleanPhone : cleanCode + cleanPhone;
        }
        return cleanPhone;
    }

    private List<String> collectRecipientEmails(Certificate cert, String... roles) {
        Set<String> emails = new LinkedHashSet<>();
        for (String role : roles) {
            if ("USER".equals(role) && cert.getUserEmail() != null && !cert.getUserEmail().isBlank()) {
                emails.add(cert.getUserEmail().trim());
            } else if ("ADMIN".equals(role) && cert.getItAdminEmail() != null && !cert.getItAdminEmail().isBlank()) {
                emails.add(cert.getItAdminEmail().trim());
            } else if ("HEAD".equals(role) && cert.getItHeadEmail() != null && !cert.getItHeadEmail().isBlank()) {
                emails.add(cert.getItHeadEmail().trim());
            }
        }
        return new ArrayList<>(emails);
    }

    private List<String> collectRecipientPhones(Certificate cert, String... roles) {
        Set<String> phones = new LinkedHashSet<>();
        for (String role : roles) {
            if ("USER".equals(role)) {
                String p = formatPhone(cert.getUserCountryCode(), cert.getUserPhone());
                if (p != null) {
                    phones.add(p);
                }
            } else if ("ADMIN".equals(role)) {
                String p = formatPhone(cert.getItAdminCountryCode(), cert.getItAdminPhone());
                if (p != null) {
                    phones.add(p);
                }
            } else if ("HEAD".equals(role)) {
                String p = formatPhone(cert.getItHeadCountryCode(), cert.getItHeadPhone());
                if (p != null) {
                    phones.add(p);
                }
            }
        }
        return new ArrayList<>(phones);
    }

    private void dispatchEmailAndSms(
            Certificate cert,
            String subject,
            String emailBody,
            String smsMessage,
            String... roles) {

        List<String> emails = collectRecipientEmails(cert, roles);
        for (String email : emails) {
            try {
                emailService.sendEmail(email, subject, emailBody);
            } catch (Exception mailEx) {
                System.out.println("EMAIL DELIVERY FAILED TO " + email + ": " + mailEx.getMessage());
            }
        }

        List<String> phones = collectRecipientPhones(cert, roles);
        for (String phone : phones) {
            try {
                boolean sent = smsService.sendSms(phone, smsMessage);
                if (!sent) {
                    System.out.println("SMS NOT SENT TO " + phone + " (gateway not configured or delivery failed)");
                }
            } catch (Exception smsEx) {
                System.out.println("SMS DELIVERY FAILED TO " + phone + ": " + smsEx.getMessage());
                smsEx.printStackTrace();
            }
        }
    }

    private boolean isCertificateRenewed(Certificate cert, CertificateAlert alert) {
        if ("RENEWED".equalsIgnoreCase(alert.getRenewalStatus())) {
            return true;
        }
        if (cert.getExpiryDate() != null && alert.getExpiryDate() != null) {
            try {
                LocalDate currentCertExpiry = LocalDate.parse(cert.getExpiryDate());
                if (currentCertExpiry.isAfter(alert.getExpiryDate())) {
                    return true;
                }
            } catch (Exception ignored) {
            }
        }
        return false;
    }

    private String nextEscalationRole(String currentRole) {
        if ("USER".equalsIgnoreCase(currentRole)) {
            return "ADMIN";
        }
        if ("ADMIN".equalsIgnoreCase(currentRole)) {
            return "HEAD";
        }
        return "USER";
    }

    public void updateMissingAIAnalyses() {
        List<CertificateAlert> alerts = alertRepository.findAll();
        System.out.println("OLD CERTIFICATE AI ANALYSIS CHECK STARTED");

        for (CertificateAlert alert : alerts) {
            try {
                if (alert.getAiAnalysis() != null && !alert.getAiAnalysis().isBlank()) {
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

                String details = "Expiry date: " + alert.getExpiryDate()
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
            } catch (Exception e) {
                System.out.println("OLD ALERT AI UPDATE ERROR: " + e.getMessage());
            }
        }

        System.out.println("OLD CERTIFICATE AI ANALYSIS CHECK COMPLETED");
    }

    @EventListener(ApplicationReadyEvent.class)
    public void checkOnStartup() {
        CompletableFuture.runAsync(() -> {
            updateMissingAIAnalyses();
            checkCertificateExpiry();
            processEscalationsAndPostAckChecks();
        });
    }

    // Daily check at 9 AM for milestone alerts (30d, 15d, <=7d daily, last date)
    @Scheduled(cron = "0 0 9 * * *", zone = "Asia/Kolkata")
    @Transactional
    public void scheduledExpiryCheck() {
        checkCertificateExpiry();
    }

    // Frequent check every 15 minutes for:
    // 1) Last 3 days: every 2 hours with User -> IT Admin -> IT Head escalation
    // 2) After acknowledge: 1 hour check if certificate is renewed; if not, resend email & SMS
    // 3) Last date: full-screen alert payload to all 3 members
    @Scheduled(fixedRate = 900000)
    @Transactional
    public void processEscalationsAndPostAckChecks() {
        List<Certificate> certificates = certificateRepository.findAll();
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = LocalDate.now();

        for (Certificate cert : certificates) {
            try {
                if (cert.getExpiryDate() == null || cert.getExpiryDate().isBlank()) {
                    continue;
                }

                LocalDate expiryDate = LocalDate.parse(cert.getExpiryDate());
                long daysRemaining = ChronoUnit.DAYS.between(today, expiryDate);

                var alertOpt = alertRepository
                        .findFirstByCertificateIdAndExpiryDateOrderByCreatedAtDesc(
                                cert.getId(), expiryDate
                        );

                if (alertOpt.isEmpty()) {
                    continue;
                }

                CertificateAlert alert = alertOpt.get();

                if (isCertificateRenewed(cert, alert)) {
                    alert.setRenewalStatus("RENEWED");
                    alert.setStatus("RENEWED");
                    alertRepository.save(alert);
                    continue;
                }

                // Rule 6: If acknowledged, wait 1 hour and check renewal; if still not renewed, resend ack email & SMS
                if (alert.isAcknowledged() && alert.getAcknowledgedAt() != null) {
                    long minsSinceAck = Duration.between(alert.getAcknowledgedAt(), now).toMinutes();
                    if (minsSinceAck >= 60) {
                        String reAckMsg = "REMINDER (1h post-ack): Certificate "
                                + cert.getCertificateName()
                                + " is still NOT renewed (Expiry: " + expiryDate
                                + "). Please renew and acknowledge again.";

                        dispatchEmailAndSms(
                                cert,
                                "ACTION REQUIRED: Certificate Still Not Renewed (1h After Ack)",
                                reAckMsg,
                                reAckMsg,
                                "USER"
                        );

                        alert.setAcknowledged(false);
                        alert.setStatus("RE_ALERT_UNACK");
                        alert.setLastNotificationAt(now);
                        alertRepository.save(alert);
                    }
                    continue;
                }

                // Rule 5: Last date (daysRemaining == 0 or expired) -> alert all 3 members with full-screen flag
                if (daysRemaining <= 0) {
                    long minsSinceLast = alert.getLastNotificationAt() != null
                            ? Duration.between(alert.getLastNotificationAt(), now).toMinutes()
                            : 999;

                    if (minsSinceLast >= 60) {
                        String lastDateText = "[FULL_SCREEN_ALERT] LAST DATE ALERT: Certificate "
                                + cert.getCertificateName()
                                + " expires today (" + expiryDate + ") or is expired! Immediate action required.";

                        dispatchEmailAndSms(
                                cert,
                                "LAST DATE ALERT: Certificate " + cert.getCertificateName(),
                                lastDateText,
                                lastDateText,
                                "USER", "ADMIN", "HEAD"
                        );

                        alert.setAlertLevel("LAST_DATE_ALERT");
                        alert.setMessage(lastDateText);
                        alert.setLastNotificationAt(now);
                        alert.setLastEscalatedAt(now);
                        alertRepository.save(alert);
                    }
                    continue;
                }

                // Rule 4: Before 3 days (daysRemaining <= 3) -> every 2 hours (120 mins) until ack, escalating across 3 members
                if (daysRemaining <= 3) {
                    long minsSinceLast = alert.getLastNotificationAt() != null
                            ? Duration.between(alert.getLastNotificationAt(), now).toMinutes()
                            : 999;

                    if (minsSinceLast >= 120) {
                        String currentRole = alert.getEscalationLevel();
                        if (currentRole == null || currentRole.isBlank()) {
                            currentRole = "USER";
                        }

                        String body = "Urgent (<=3 days left): Certificate "
                                + cert.getCertificateName()
                                + " expires in " + daysRemaining + " day(s) (" + expiryDate
                                + "). Escalation target: " + currentRole
                                + ". Please renew and acknowledge.";

                        dispatchEmailAndSms(
                                cert,
                                "URGENT (<=3 Days): Certificate Renewal Escalation - " + cert.getCertificateName(),
                                body,
                                body,
                                currentRole
                        );

                        alert.setEscalationLevel(nextEscalationRole(currentRole));
                        alert.setLastEscalatedAt(now);
                        alert.setLastNotificationAt(now);
                        alertRepository.save(alert);
                    }
                }

            } catch (Exception e) {
                System.out.println("ESCALATION/POST-ACK ERROR FOR "
                        + cert.getCertificateName() + ": " + e.getMessage());
            }
        }
    }

    public void checkCertificateExpiry() {
        List<Certificate> certificates = certificateRepository.findAll();
        System.out.println("CERTIFICATE EXPIRY CHECK STARTED");

        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();

        for (Certificate certificate : certificates) {
            try {
                if (certificate.getExpiryDate() == null || certificate.getExpiryDate().isBlank()) {
                    continue;
                }

                LocalDate expiryDate = LocalDate.parse(certificate.getExpiryDate());
                long daysRemaining = ChronoUnit.DAYS.between(today, expiryDate);

                String reminderLevel = null;
                String subject = null;
                String message = null;
                String[] targetRoles = new String[]{"USER"};

                if (daysRemaining > 15 && daysRemaining <= 30) {
                    reminderLevel = "REMINDER_30_DAYS";
                    subject = "Certificate Expiry Alert - " + daysRemaining + " Days Remaining";
                    message = "Certificate " + certificate.getCertificateName()
                            + " will expire in " + daysRemaining + " days (" + expiryDate + ").";
                } else if (daysRemaining > 7 && daysRemaining <= 15) {
                    reminderLevel = "REMINDER_15_DAYS";
                    subject = "Certificate Expiry Alert - " + daysRemaining + " Days Remaining";
                    message = "Certificate " + certificate.getCertificateName()
                            + " will expire in " + daysRemaining + " days (" + expiryDate + "). Please plan renewal.";
                } else if (daysRemaining > 3 && daysRemaining <= 7) {
                    reminderLevel = "REMINDER_7_DAYS";
                    subject = "Daily Certificate Expiry Reminder - " + daysRemaining + " Days Left";
                    message = "Daily Reminder: Certificate " + certificate.getCertificateName()
                            + " will expire in " + daysRemaining + " days (" + expiryDate + ").";
                } else if (daysRemaining > 0 && daysRemaining <= 3) {
                    reminderLevel = "URGENT_3_DAYS";
                    subject = "Urgent Certificate Expiry Alert - " + daysRemaining + " Day(s) Left";
                    message = "Urgent: Certificate " + certificate.getCertificateName()
                            + " expires in " + daysRemaining + " day(s) (" + expiryDate + ").";
                } else if (daysRemaining <= 0) {
                    reminderLevel = "LAST_DATE_ALERT";
                    subject = "LAST DATE ALERT: Certificate " + certificate.getCertificateName();
                    message = "[FULL_SCREEN_ALERT] LAST DATE ALERT: Certificate "
                            + certificate.getCertificateName()
                            + " reaches expiry/last date (" + expiryDate + ") today!";
                    targetRoles = new String[]{"USER", "ADMIN", "HEAD"};
                }

                if (reminderLevel == null) {
                    continue;
                }

                boolean alreadyExists = alertRepository
                        .existsByCertificateIdAndAlertLevelAndExpiryDate(
                                certificate.getId(),
                                reminderLevel,
                                expiryDate
                        );

                if (alreadyExists) {
                    if (daysRemaining > 3 && daysRemaining <= 7) {
                        var existingOpt = alertRepository
                                .findFirstByCertificateIdAndExpiryDateOrderByCreatedAtDesc(
                                        certificate.getId(), expiryDate
                                );
                        if (existingOpt.isPresent()) {
                            CertificateAlert existing = existingOpt.get();
                            long hoursSinceLast = existing.getLastNotificationAt() != null
                                    ? Duration.between(existing.getLastNotificationAt(), now).toHours()
                                    : 24;
                            if (hoursSinceLast >= 24) {
                                dispatchEmailAndSms(certificate, subject, message, message, targetRoles);
                                existing.setLastNotificationAt(now);
                                alertRepository.save(existing);
                            }
                        }
                    }
                    continue;
                }

                String details = "Expiry date: " + expiryDate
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
                        aiAnalysis.startsWith("AI analysis unavailable") ? null : aiAnalysis
                );
                alert.setStatus("NEW");
                alert.setEscalationLevel("USER");
                alert.setLastNotificationAt(now);

                alertRepository.save(alert);

                dispatchEmailAndSms(
                        certificate,
                        subject,
                        message + "\n\nAI Analysis:\n" + aiAnalysis,
                        message,
                        targetRoles
                );

            } catch (Exception e) {
                System.out.println("Unable to process certificate: "
                        + certificate.getCertificateName() + " | Error: " + e.getMessage());
            }
        }

        System.out.println("CERTIFICATE EXPIRY CHECK COMPLETED");
    }
}
