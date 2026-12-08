package com.certtracker.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.*;

import com.certtracker.entity.Website;
import com.certtracker.repository.WebsiteRepository;

@RestController
@RequestMapping("/api/monitoring/website")
public class WebsiteSummaryController {

    private final WebsiteRepository repository;

    public WebsiteSummaryController(WebsiteRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/summary")
    public Map<String, Object> getSummary() {

        List<Website> list = repository.findAll();

        int healthy = 0, warning = 0, critical = 0, unknown = 0;

        for (Website item : list) {
            String status = item.getStatus();

            if (status == null) {
                unknown++;
            } else if (status.equalsIgnoreCase("UP")) {
                healthy++;
            } else if (status.equalsIgnoreCase("WARNING")) {
                warning++;
            } else if (status.equalsIgnoreCase("DOWN")) {
                critical++;
            } else {
                unknown++;
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("totalWebsites", list.size());
        result.put("healthy", healthy);
        result.put("warning", warning);
        result.put("critical", critical);
        result.put("unknown", unknown);

        return result;
    }
}
