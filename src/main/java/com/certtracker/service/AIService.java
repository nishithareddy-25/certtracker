package com.certtracker.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
@Service
public class AIService {

    private static final Logger log =
            LoggerFactory.getLogger(AIService.class);

    private final ChatClient chatClient;

    public AIService(
            ObjectProvider<ChatClient.Builder> builderProvider,
            @Value("${GEMINI_API_KEY:}") String apiKey) {

        if (apiKey == null || apiKey.isBlank()) {
            this.chatClient = null;
            log.info("Gemini not configured. Using rule-based fallback.");
            return;
        }

        ChatClient.Builder builder = builderProvider.getIfAvailable();
        this.chatClient = builder != null ? builder.build() : null;
    }

    public boolean isAvailable() {
        return chatClient != null;
    }

    public String generateResponse(String prompt) {

        if (!isAvailable()) {
            return "Gemini AI is not configured. Check GEMINI_API_KEY.";
        }

        try {
            return chatClient.prompt()
                    .system("""
                        You are CertTracker AI, an IT infrastructure
                        monitoring assistant.

                        Provide technically accurate, practical
                        and easy-to-understand answers.
                        Never invent monitoring measurements.
                        """)
                    .user(prompt)
                    .call()
                    .content();

        } catch (Exception e) {
            log.warn("Gemini request failed", e);
            return "Gemini AI is temporarily unavailable. "
                    + "Please check the backend configuration.";
        }
    }

    public String analyzeAlert(
            String alertType,
            String resourceName,
            String details) {

        if (!isAvailable()) {
            return generateFallbackAnalysis(
                    alertType, resourceName, details);
        }

        String prompt = """
                Analyze this infrastructure monitoring alert.

                Alert Type: %s
                Resource: %s
                Details: %s

                Provide the following:

                1. Possible Root Cause
                2. Risk Level (LOW, MEDIUM, HIGH, CRITICAL)
                3. Potential Impact
                4. Recommended Corrective Actions
                5. Prevention Steps

                Rules:
                - Use only the supplied information.
                - Do not invent measurements.
                - Distinguish confirmed facts from possibilities.
                - Give actionable technical recommendations.
                - Use clear professional language.
                """.formatted(alertType, resourceName, details);

        try {
            return chatClient.prompt()
                    .system("""
                        You are CertTracker AI, an expert IT
                        infrastructure monitoring analyst.
                        """)
                    .user(prompt)
                    .call()
                    .content();

        } catch (Exception e) {
            log.warn("Gemini alert analysis failed", e);

            return generateFallbackAnalysis(
                    alertType, resourceName, details)
                    + "\n\nGemini is temporarily unavailable.";
        }
    }

    private String generateFallbackAnalysis(
            String alertType,
            String resourceName,
            String details) {

        String analysis;

        switch (alertType.toUpperCase()) {

            case "CPU_USAGE", "HIGH_RESOURCE_SATURATION" ->
                analysis = """
                    Possible Cause: High processor utilization.
                    Risk Level: HIGH
                    Impact: Reduced system responsiveness.
                    Recommended Solution: Inspect CPU-consuming processes.
                    Prevention: Configure CPU utilization alerts.
                    """;

            case "MEMORY_USAGE" ->
                analysis = """
                    Possible Cause: High memory consumption.
                    Risk Level: HIGH
                    Impact: Application slowdown or memory exhaustion.
                    Recommended Solution: Investigate memory-consuming processes.
                    Prevention: Monitor memory utilization trends.
                    """;

            case "DISK_USAGE" ->
                analysis = """
                    Possible Cause: Storage capacity nearing its limit.
                    Risk Level: CRITICAL
                    Impact: Potential write failures.
                    Recommended Solution: Investigate disk consumption.
                    Prevention: Configure disk capacity alerts.
                    """;

            case "SERVER_DOWN", "NETWORK DEVICE DOWN",
                 "NETWORK_DEVICE_DOWN" ->
                analysis = """
                    Possible Cause: Network interruption or unavailable host.
                    Risk Level: CRITICAL
                    Impact: Loss of monitoring visibility.
                    Recommended Solution: Verify connectivity and host availability.
                    Prevention: Configure heartbeat monitoring.
                    """;

            case "RECOVERY" ->
                analysis = """
                    Possible Cause: Resource recovered after an outage.
                    Risk Level: LOW
                    Impact: Monitoring availability restored.
                    Recommended Solution: Verify normal operation.
                    Prevention: Investigate the original outage.
                    """;

            default ->
                analysis = """
                    Possible Cause: Requires further investigation.
                    Risk Level: MEDIUM
                    Impact: Depends on the affected resource.
                    Recommended Solution: Inspect the supplied alert details.
                    Prevention: Configure appropriate monitoring thresholds.
                    """;
        }

        return """
                AUTOMATED FALLBACK ANALYSIS

                Resource: %s
                Alert Type: %s

                %s

                Additional Details:
                %s

                Note: This is rule-based analysis, not Gemini-generated output.
                """.formatted(
                resourceName, alertType, analysis, details);
    }
}
