package com.certtracker.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailNotificationService {

    @Autowired
    private JavaMailSender mailSender;

    public void sendEmail(String recipient, String subject, String message) {

        try {
            SimpleMailMessage email = new SimpleMailMessage();

            email.setTo(recipient);
            email.setSubject(subject);
            email.setText(message);

            mailSender.send(email);

            System.out.println("EMAIL SENT SUCCESSFULLY TO: " + recipient);

        } catch (Exception e) {
            System.out.println("EMAIL FAILED: " + e.getMessage());
            throw new RuntimeException(e);
        }
    }
}
