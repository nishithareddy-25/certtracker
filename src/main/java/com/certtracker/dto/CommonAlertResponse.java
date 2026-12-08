package com.certtracker.dto;

import java.time.LocalDateTime;

public record CommonAlertResponse(
        String module,
        Long alertId,
        Long resourceId,
        String resourceName,
        String resourceUrl,
        String alertType,
        String severity,
        String message,
        String aiAnalysis,
        boolean acknowledged,
        boolean read,
        LocalDateTime createdAt,
        LocalDateTime acknowledgedAt
        ) {

}
