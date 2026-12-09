package com.certtracker.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

@Service
public class SmsNotificationService {

    private static final HttpClient httpClient = HttpClient.newHttpClient();

    @Value("${sms.api.url:}")
    private String smsApiUrl;

    @Value("${sms.api.key:}")
    private String smsApiKey;

    @Value("${sms.from:}")
    private String smsFrom;

    public boolean sendSms(String to, String message) {
        if (to == null || to.isBlank()) {
            return false;
        }
        if (smsApiUrl == null || smsApiUrl.isBlank()) {
            System.out.println("SMS gateway not configured (sms.api.url missing); skipping SMS to " + to);
            return false;
        }

        try {
            String json = "{\"to\":\"" + escapeJson(to)
                    + "\",\"from\":\"" + escapeJson(smsFrom != null ? smsFrom : "")
                    + "\",\"body\":\"" + escapeJson(message) + "\"}";

            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(smsApiUrl))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8));

            if (smsApiKey != null && !smsApiKey.isBlank()) {
                builder.header("Authorization", "Bearer " + smsApiKey);
            }

            HttpResponse<String> response = httpClient.send(builder.build(),
                    HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                System.out.println("SMS SENT SUCCESSFULLY TO: " + to + " (HTTP " + response.statusCode() + ")");
                return true;
            } else {
                System.out.println("SMS DELIVERY FAILED TO " + to + " (HTTP " + response.statusCode() + "): " + response.body());
                return false;
            }
        } catch (Exception e) {
            System.out.println("SMS DELIVERY FAILED TO " + to + ": " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }

    private static String escapeJson(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}
