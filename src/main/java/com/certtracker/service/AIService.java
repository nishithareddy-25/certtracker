package com.certtracker.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(name = "spring.ai.ollama.base-url", matchIfMissing = false)
public class AIService {

    private final ChatClient chatClient;
    private final boolean available;

    public AIService(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.build();
        this.available = true;
    }

    public AIService() {
        this.chatClient = null;
        this.available = false;
    }

    public boolean isAvailable() {
        return available && chatClient != null;
    }

    public String generateResponse(String prompt) {
        if (!isAvailable()) {
            return "AI service is not configured. Please set up Ollama (spring.ai.ollama.base-url) to enable AI features.";
        }
        try {
            return chatClient.prompt()
                    .user(prompt)
                    .call()
                    .content();
        } catch (Exception e) {
            return "AI analysis failed: " + e.getMessage() + ". Check if Ollama is running and accessible.";
        }
    }

    public String analyzeAlert(String alertType, String resourceName,
            String details) {

        if (!isAvailable()) {
            return generateFallbackAnalysis(alertType, resourceName, details);
        }

        String prompt = """
                You are an AI assistant for a Unified IT Monitoring System.

                Analyze the following monitoring alert.

                Alert Type: %s
                Resource Name: %s
                Details: %s

                Give your response in this format:

                1. Possible Cause
                2. Risk Level (LOW, MEDIUM, HIGH, CRITICAL)
                3. Impact
                4. Recommended Solution
                5. Prevention Steps

                Use simple and clear language.
                Do not assume facts that are not provided.
                """.formatted(alertType, resourceName, details);

        try {
            return chatClient.prompt()
                    .user(prompt)
                    .call()
                    .content();
        } catch (Exception e) {
            return generateFallbackAnalysis(alertType, resourceName, details) + "\n\n(Note: Ollama error: " + e.getMessage() + ")";
        }
    }

    private String generateFallbackAnalysis(String alertType, String resourceName, String details) {
        StringBuilder analysis = new StringBuilder();
        analysis.append("=== AUTOMATED FALLBACK ANALYSIS (Ollama not configured) ===\n\n");
        analysis.append("Resource: ").append(resourceName).append("\n");
        analysis.append("Alert Type: ").append(alertType).append("\n\n");

        switch (alertType.toUpperCase()) {
            case "CPU_USAGE", "HIGH_RESOURCE_SATURATION" -> {
                analysis.append("1. Possible Cause: High CPU utilization detected. Common causes include runaway processes, insufficient capacity, or application bugs.\n");
                analysis.append("2. Risk Level: HIGH\n");
                analysis.append("3. Impact: System responsiveness degraded, potential service delays or timeouts.\n");
                analysis.append("4. Recommended Solution: Identify top CPU consumers (top/htop/taskmgr), optimize code, or scale horizontally.\n");
                analysis.append("5. Prevention Steps: Set up CPU alerts at 70%, implement auto-scaling, profile application regularly.\n");
            }
            case "MEMORY_USAGE" -> {
                analysis.append("1. Possible Cause: Memory pressure from memory leaks, large datasets, or insufficient heap/physical RAM.\n");
                analysis.append("2. Risk Level: HIGH\n");
                analysis.append("3. Impact: Swapping/thrashing, OOM kills, application crashes.\n");
                analysis.append("4. Recommended Solution: Check for memory leaks, increase heap/RAM, optimize data structures.\n");
                analysis.append("5. Prevention Steps: Monitor memory trends, set alerts at 75%, enable heap dumps on OOM.\n");
            }
            case "DISK_USAGE" -> {
                analysis.append("1. Possible Cause: Disk filling up due to logs, temporary files, database growth, or lack of rotation.\n");
                analysis.append("2. Risk Level: CRITICAL\n");
                analysis.append("3. Impact: Write failures, database corruption, service outages.\n");
                analysis.append("4. Recommended Solution: Clean old logs, rotate logs, archive data, expand volume.\n");
                analysis.append("5. Prevention Steps: Enable log rotation, monitor disk at 70%, set up automated cleanup.\n");
            }
            case "SERVER_DOWN", "NETWORK DEVICE DOWN" -> {
                analysis.append("1. Possible Cause: Host powered off, network partition, firewall blocking, or agent/collector failure.\n");
                analysis.append("2. Risk Level: CRITICAL\n");
                analysis.append("3. Impact: Complete loss of visibility and service availability for this resource.\n");
                analysis.append("4. Recommended Solution: Verify power/network, check firewall rules, restart agent/collector.\n");
                analysis.append("5. Prevention Steps: Enable redundant monitoring, configure heartbeat alerts, use multiple check paths.\n");
            }
            case "RECOVERY" -> {
                analysis.append("1. Possible Cause: Host/network restored after outage.\n");
                analysis.append("2. Risk Level: LOW\n");
                analysis.append("3. Impact: Service restored, monitoring resumed.\n");
                analysis.append("4. Recommended Solution: Verify metrics are reporting normally, check for data gaps.\n");
                analysis.append("5. Prevention Steps: Investigate root cause of prior outage to prevent recurrence.\n");
            }
            case "HEALTH_CHECK" -> {
                analysis.append("1. Possible Cause: Routine health check assessment.\n");
                analysis.append("2. Risk Level: LOW\n");
                analysis.append("3. Impact: Informational - system operating within expected parameters.\n");
                analysis.append("4. Recommended Solution: No action required if metrics are normal.\n");
                analysis.append("5. Prevention Steps: Continue regular monitoring.\n");
            }
            default -> {
                analysis.append("1. Possible Cause: ").append(details).append("\n");
                analysis.append("2. Risk Level: MEDIUM\n");
                analysis.append("3. Impact: Depends on specific alert context.\n");
                analysis.append("4. Recommended Solution: Investigate the specific alert details.\n");
                analysis.append("5. Prevention Steps: Configure Ollama for detailed AI analysis.\n");
            }
        }

        analysis.append("\n--- To enable detailed AI analysis, set OLLAMA_BASE_URL environment variable ---");
        return analysis.toString();
    }
}
