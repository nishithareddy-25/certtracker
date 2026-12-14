package com.certtracker.controller;

import com.certtracker.entity.Website;
import com.certtracker.repository.WebsiteRepository;
import com.certtracker.service.WebsiteMonitoringService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/websites")
@CrossOrigin(origins = "*")
public class WebsiteController {

    @Autowired
    private WebsiteRepository websiteRepository;

    @Autowired
    private WebsiteMonitoringService monitoringService;

    // Add website
    @PostMapping
    public ResponseEntity<?> addWebsite(@RequestBody Website website) {
        if (website.getUrl() == null || website.getUrl().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Website URL is required."));
        }
        try {
            URI uri = URI.create(website.getUrl().trim());
            if (!"http".equalsIgnoreCase(uri.getScheme()) && !"https".equalsIgnoreCase(uri.getScheme())) {
                return ResponseEntity.badRequest().body(Map.of("message", "URL must start with http:// or https://"));
            }
            website.setUrl(uri.toString());
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", "Invalid website URL."));
        }

        if (website.getWebsiteName() == null || website.getWebsiteName().isBlank()) {
            website.setWebsiteName(website.getUrl());
        }
        website.setStatus("UNKNOWN");

        if (websiteRepository.existsByUrlIgnoreCase(website.getUrl())) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "A website with URL " + website.getUrl() + " already exists"));
        }

        return ResponseEntity.ok(websiteRepository.save(website));
    }

    // Get all websites
    @GetMapping
    public List<Website> getAllWebsites() {

        return websiteRepository.findAll();
    }

    // Get website by ID
    @GetMapping("/{id}")
    public Website getWebsite(@PathVariable Long id) {

        return websiteRepository.findById(id)
                .orElseThrow(
                        () -> new RuntimeException("Website not found")
                );
    }

    // Manual website availability check
    @PostMapping("/{id}/check")
    public Website checkWebsite(@PathVariable Long id) {

        return monitoringService.checkWebsiteManually(id);
    }

    // Delete website
    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteWebsite(@PathVariable Long id) {
        if (!websiteRepository.existsById(id)) {
            return ResponseEntity.status(404).body(Map.of("message", "Website not found"));
        }
        websiteRepository.deleteById(id);
        return ResponseEntity.ok(Map.of("message", "Website deleted successfully"));
    }
}
