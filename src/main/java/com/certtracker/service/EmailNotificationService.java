package com.certtracker.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailNotificationService {

    @Autowired
    private JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    public void sendEmail(String recipient, String subject, String message) {

        try {
            SimpleMailMessage email = new SimpleMailMessage();

            if (mailUsername != null && !mailUsername.isBlank()) {
                email.setFrom(mailUsername);
            }

            email.setTo(recipient);
            email.setSubject(subject);
            email.setText(message);

            mailSender.send(email);

            System.out.println("EMAIL SENT SUCCESSFULLY TO: " + recipient);

        } catch (Exception e) {
            System.out.println("EMAIL FAILED TO: " + recipient);
            e.printStackTrace();
            throw new RuntimeException(e);
        }
    }
}
