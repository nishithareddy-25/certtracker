package com.certtracker.service;

import org.springframework.stereotype.Service;

import com.certtracker.entity.MonitoringHistory;
import com.certtracker.repository.MonitoringHistoryRepository;

@Service
public class MonitoringHistoryService {

    private final MonitoringHistoryRepository repository;

    public MonitoringHistoryService(
            MonitoringHistoryRepository repository) {
        this.repository = repository;
    }

    public void saveHistory(
            String module,
            Long resourceId,
            String resourceName,
            String status,
            Integer responseTime) {

        // Get previous history
        MonitoringHistory previous
                = repository.findTopByModuleAndResourceIdOrderByRecordedAtDesc(
                        module, resourceId);

        // Debug information
        System.out.println("========== HISTORY CHECK ==========");
        System.out.println("MODULE: " + module);
        System.out.println("RESOURCE ID: " + resourceId);
        System.out.println("PREVIOUS STATUS: "
                + (previous == null ? "NULL" : previous.getStatus()));
        System.out.println("CURRENT STATUS: " + status);

        // If status is unchanged, skip saving
        if (previous != null
                && previous.getStatus() != null
                && status != null
                && previous.getStatus().trim()
                        .equalsIgnoreCase(status.trim())) {

            System.out.println("HISTORY SKIPPED - STATUS UNCHANGED");
            System.out.println("==================================");
            return;
        }

        // First record or status changed
        MonitoringHistory history = new MonitoringHistory();

        history.setModule(module);
        history.setResourceId(resourceId);
        history.setResourceName(resourceName);
        history.setStatus(status);
        history.setResponseTime(responseTime);

        repository.save(history);

        System.out.println("HISTORY SAVED - STATUS CHANGED");
        System.out.println("==================================");
    }
}
