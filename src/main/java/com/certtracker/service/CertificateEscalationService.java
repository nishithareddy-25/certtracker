package com.certtracker.service;

import com.certtracker.entity.Certificate;
import com.certtracker.entity.CertificateAlert;

import com.certtracker.certtracker.repository.UniversalCertificateRepository;
import com.certtracker.repository.CertificateAlertRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class CertificateEscalationService {

    @Autowired
    private UniversalCertificateRepository certificateRepository;

    @Autowired
    private CertificateAlertRepository alertRepository;

    @Autowired
    private EmailNotificationService emailService;

    // Check escalation every minute
    @Scheduled(fixedRate = 60000)
    @Transactional
    public void checkEscalations() {

        List<CertificateAlert> alerts = alertRepository.findAll();

        LocalDateTime now = LocalDateTime.now();

        for (CertificateAlert alert : alerts) {

            try {

                // Stop if certificate is renewed
                if ("RENEWED".equalsIgnoreCase(
                        alert.getRenewalStatus())) {
                    continue;
                }

                if (alert.getCertificateId() == null) {
                    continue;
                }

                Certificate certificate
                        = certificateRepository.findById(
                                alert.getCertificateId()
                        ).orElse(null);

                if (certificate == null) {
                    continue;
                }

                String level = alert.getEscalationLevel();

                if (level == null) {
                    level = "USER";
                }

                // USER TO IT ADMINISTRATOR
                if ("USER".equalsIgnoreCase(level)) {

                    LocalDateTime escalationTime = null;

                    // No acknowledgement within 1 hour
                    if (!alert.isAcknowledged()
                            && alert.getCreatedAt() != null) {

                        escalationTime
                                = alert.getCreatedAt().plusHours(1);
                    } // Acknowledged but not renewed within 2 hours
                    else if (alert.isAcknowledged()
                            && alert.getAcknowledgedAt() != null) {

                        escalationTime
                                = alert.getAcknowledgedAt().plusHours(2);
                    }

                    if (escalationTime == null
                            || now.isBefore(escalationTime)) {
                        continue;
                    }

                    String adminEmail
                            = certificate.getItAdminEmail();

                    // Do not escalate without a configured email
                    if (adminEmail == null || adminEmail.isBlank()) {
                        continue;
                    }

                    alert.setEscalationLevel("IT_ADMIN");
                    alert.setLastEscalatedAt(now);
                    alert.setNextEscalationAt(now.plusHours(1));

                    alertRepository.save(alert);

                    try {
                        emailService.sendEmail(
                                adminEmail,
                                "Certificate Escalation - IT Administrator",
                                "Certificate renewal requires attention.\n"
                                + "Certificate: "
                                + certificate.getCertificateName()
                                + "\nExpiry Date: "
                                + alert.getExpiryDate()
                                + "\nAcknowledged: "
                                + alert.isAcknowledged()
                                + "\nPlease take immediate action."
                        );
                        System.out.println(
                                "ESCALATED TO IT ADMINISTRATOR: "
                                + adminEmail
                        );
                    } catch (Exception mailEx) {
                        System.out.println("IT_ADMIN ESCALATION EMAIL FAILED: " + mailEx.getMessage());
                    }
                } // IT ADMINISTRATOR TO IT OPERATIONS HEAD
                else if ("IT_ADMIN".equalsIgnoreCase(level)) {

                    LocalDateTime nextEscalation
                            = alert.getNextEscalationAt();

                    if (nextEscalation == null
                            || now.isBefore(nextEscalation)) {
                        continue;
                    }

                    String headEmail
                            = certificate.getItHeadEmail();

                    // Do not escalate without a configured email
                    if (headEmail == null || headEmail.isBlank()) {
                        continue;
                    }

                    alert.setEscalationLevel("IT_HEAD");
                    alert.setLastEscalatedAt(now);
                    alert.setNextEscalationAt(null);

                    alertRepository.save(alert);

                    try {
                        emailService.sendEmail(
                                headEmail,
                                "Critical Certificate Escalation - IT Operations Head",
                                "Certificate renewal is still pending.\n"
                                + "Certificate: "
                                + certificate.getCertificateName()
                                + "\nExpiry Date: "
                                + alert.getExpiryDate()
                                + "\nIT Administrator has already been notified."
                                + "\nPlease take immediate action."
                        );
                        System.out.println(
                                "ESCALATED TO IT OPERATIONS HEAD: "
                                + headEmail
                        );
                    } catch (Exception mailEx) {
                        System.out.println("IT_HEAD ESCALATION EMAIL FAILED: " + mailEx.getMessage());
                    }
                }

            } catch (Exception e) {

                System.out.println(
                        "ESCALATION ERROR: " + e.getMessage()
                );
            }
        }
    }
}
