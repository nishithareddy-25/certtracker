package com.certtracker.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "server_metrics")
public class ServerMetric {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String serverName;

    @Column(unique = true)
    private String instanceId;
    private String region;
    private String serverType;      // AWS_EC2, LOCAL_MACHINE, WINDOWS_SERVER, LINUX_SERVER

    private Double cpuUsage;
    private Double memoryUsage;
    private Double diskUsage;

    // Additional AWS-equivalent Telemetry Metrics
    private Double networkInKB;
    private Double networkOutKB;
    private Long diskReadOps;
    private Long diskWriteOps;
    private String uptime;
    private Double latencyMs;

    private String status;
    private LocalDateTime lastChecked;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getServerName() {
        return serverName;
    }

    public void setServerName(String serverName) {
        this.serverName = serverName;
    }

    public String getInstanceId() {
        return instanceId;
    }

    public void setInstanceId(String instanceId) {
        this.instanceId = instanceId;
    }

    public String getRegion() {
        return region;
    }

    public void setRegion(String region) {
        this.region = region;
    }

    public String getServerType() {
        return serverType;
    }

    public void setServerType(String serverType) {
        this.serverType = serverType;
    }

    public Double getCpuUsage() {
        return cpuUsage;
    }

    public void setCpuUsage(Double cpuUsage) {
        this.cpuUsage = cpuUsage;
    }

    public Double getMemoryUsage() {
        return memoryUsage;
    }

    public void setMemoryUsage(Double memoryUsage) {
        this.memoryUsage = memoryUsage;
    }

    public Double getDiskUsage() {
        return diskUsage;
    }

    public void setDiskUsage(Double diskUsage) {
        this.diskUsage = diskUsage;
    }

    public Double getNetworkInKB() {
        return networkInKB;
    }

    public void setNetworkInKB(Double networkInKB) {
        this.networkInKB = networkInKB;
    }

    public Double getNetworkOutKB() {
        return networkOutKB;
    }

    public void setNetworkOutKB(Double networkOutKB) {
        this.networkOutKB = networkOutKB;
    }

    public Long getDiskReadOps() {
        return diskReadOps;
    }

    public void setDiskReadOps(Long diskReadOps) {
        this.diskReadOps = diskReadOps;
    }

    public Long getDiskWriteOps() {
        return diskWriteOps;
    }

    public void setDiskWriteOps(Long diskWriteOps) {
        this.diskWriteOps = diskWriteOps;
    }

    public String getUptime() {
        return uptime;
    }

    public void setUptime(String uptime) {
        this.uptime = uptime;
    }

    public Double getLatencyMs() {
        return latencyMs;
    }

    public void setLatencyMs(Double latencyMs) {
        this.latencyMs = latencyMs;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getLastChecked() {
        return lastChecked;
    }

    public void setLastChecked(LocalDateTime lastChecked) {
        this.lastChecked = lastChecked;
    }
}
