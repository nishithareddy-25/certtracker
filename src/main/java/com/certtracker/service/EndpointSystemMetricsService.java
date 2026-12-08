package com.certtracker.service;

import org.springframework.stereotype.Service;
import oshi.SystemInfo;
import oshi.hardware.CentralProcessor;
import oshi.hardware.GlobalMemory;
import oshi.software.os.FileSystem;
import oshi.software.os.OSFileStore;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class EndpointSystemMetricsService {

    private final SystemInfo systemInfo = new SystemInfo();

    public Map<String, Object> getSystemMetrics() {

        Map<String, Object> metrics = new LinkedHashMap<>();

        try {
            // CPU Usage
            CentralProcessor processor
                    = systemInfo.getHardware().getProcessor();

            double cpuUsage
                    = processor.getSystemCpuLoad(1000) * 100.0;

            // Memory Usage
            GlobalMemory memory
                    = systemInfo.getHardware().getMemory();

            long totalMemory = memory.getTotal();
            long availableMemory = memory.getAvailable();

            double memoryUsage = 0.0;

            if (totalMemory > 0) {
                memoryUsage
                        = ((double) (totalMemory - availableMemory)
                        / totalMemory) * 100.0;
            }

            // Disk Usage
            FileSystem fileSystem
                    = systemInfo.getOperatingSystem().getFileSystem();

            OSFileStore selectedDisk = null;

            String systemDrive = System.getenv("SystemDrive");

            for (OSFileStore disk : fileSystem.getFileStores()) {

                if (disk.getTotalSpace() <= 0) {
                    continue;
                }

                if (systemDrive != null
                        && disk.getMount().equalsIgnoreCase(systemDrive + "\\")) {
                    selectedDisk = disk;
                    break;
                }

                if (selectedDisk == null) {
                    selectedDisk = disk;
                }
            }

            double diskUsage = 0.0;

            if (selectedDisk != null
                    && selectedDisk.getTotalSpace() > 0) {

                long totalDisk = selectedDisk.getTotalSpace();
                long freeDisk = selectedDisk.getUsableSpace();

                diskUsage
                        = ((double) (totalDisk - freeDisk)
                        / totalDisk) * 100.0;
            }

            metrics.put("cpuUsage", round(cpuUsage));
            metrics.put("memoryUsage", round(memoryUsage));
            metrics.put("diskUsage", round(diskUsage));
            String hostname = System.getenv("COMPUTERNAME");
            if (hostname == null || hostname.isBlank()) {
                hostname = System.getenv("HOSTNAME");
            }
            if (hostname == null || hostname.isBlank()) {
                try {
                    hostname = java.net.InetAddress.getLocalHost().getHostName();
                } catch (Exception ignored) {
                    hostname = "unknown-host";
                }
            }
            metrics.put("hostname", hostname);

            return metrics;

        } catch (Exception e) {
            throw new RuntimeException(
                    "Unable to collect system metrics: " + e.getMessage(), e);
        }
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
