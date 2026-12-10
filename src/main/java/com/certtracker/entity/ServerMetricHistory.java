package com.certtracker.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "server_metric_history", indexes = {
    @Index(name = "idx_server_metric_history_instance_time", columnList = "instance_id, timestamp"),
    @Index(name = "idx_server_metric_history_metric_time", columnList = "metric_name, timestamp")
})
public class ServerMetricHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "instance_id")
    private String instanceId;

    @Column(name = "server_name")
    private String serverName;

    @Column(name = "metric_name")
    private String metricName;

    @Column(name = "metric_value")
    private Double value;

    private Instant timestamp;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getInstanceId() {
        return instanceId;
    }

    public void setInstanceId(String instanceId) {
        this.instanceId = instanceId;
    }

    public String getServerName() {
        return serverName;
    }

    public void setServerName(String serverName) {
        this.serverName = serverName;
    }

    public String getMetricName() {
        return metricName;
    }

    public void setMetricName(String metricName) {
        this.metricName = metricName;
    }

    public Double getValue() {
        return value;
    }

    public void setValue(Double value) {
        this.value = value;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }
}