package com.certtracker.dto;

import java.time.Instant;

public class MetricsIngestionRequest {

    private String assetId;
    private String hostname;
    private String metric;
    private Double value;
    private Long ts;

    public String getAssetId() {
        return assetId;
    }

    public void setAssetId(String assetId) {
        this.assetId = assetId;
    }

    public String getHostname() {
        return hostname;
    }

    public void setHostname(String hostname) {
        this.hostname = hostname;
    }

    public String getMetric() {
        return metric;
    }

    public void setMetric(String metric) {
        this.metric = metric;
    }

    public Double getValue() {
        return value;
    }

    public void setValue(Double value) {
        this.value = value;
    }

    public Long getTs() {
        return ts;
    }

    public void setTs(Long ts) {
        this.ts = ts;
    }

    public Instant getTimestamp() {
        if (ts != null) {
            return Instant.ofEpochMilli(ts);
        }
        return Instant.now();
    }

    public String getIdentifier() {
        return assetId != null ? assetId : hostname;
    }
}