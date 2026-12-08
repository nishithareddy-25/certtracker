package com.certtracker.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

@Service
public class AIService {

    private final ChatClient chatClient;

    public AIService(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.build();
    }

    public String generateResponse(String prompt) {
        return chatClient.prompt()
                .user(prompt)
                .call()
                .content();
    }

    public String analyzeAlert(String alertType, String resourceName,
            String details) {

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

        return chatClient.prompt()
                .user(prompt)
                .call()
                .content();
    }
}
