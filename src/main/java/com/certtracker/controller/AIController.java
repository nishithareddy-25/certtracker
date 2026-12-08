package com.certtracker.controller;

import com.certtracker.service.AIService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/ai")
@CrossOrigin(origins = "*")
public class AIController {

    private final AIService aiService;

    public AIController(AIService aiService) {
        this.aiService = aiService;
    }

    @PostMapping("/ask")
    public Map<String, String> askAI(
            @RequestBody Map<String, String> request) {

        String prompt = request.get("prompt");

        if (prompt == null || prompt.isBlank()) {
            return Map.of("error", "Please enter a question");
        }

        String response = aiService.generateResponse(prompt);

        return Map.of(
                "question", prompt,
                "answer", response
        );
    }

    @PostMapping("/analyze-alert")
    public Map<String, String> analyzeAlert(
            @RequestBody Map<String, String> request) {

        String alertType = request.get("alertType");
        String resourceName = request.get("resourceName");
        String details = request.get("details");

        if (alertType == null || resourceName == null || details == null
                || alertType.isBlank() || resourceName.isBlank()
                || details.isBlank()) {
            return Map.of("error", "Please provide all alert details");
        }

        String analysis = aiService.analyzeAlert(
                alertType, resourceName, details);

        return Map.of("analysis", analysis);
    }
}
