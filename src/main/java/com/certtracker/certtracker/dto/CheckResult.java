package com.certtracker.certtracker.dto;

public class CheckResult {

    private String label;
    private Boolean passed;

    public CheckResult(String label, Boolean passed) {
        this.label = label;
        this.passed = passed;
    }

    public String getLabel() {
        return label;
    }

    public Boolean getPassed() {
        return passed;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public void setPassed(Boolean passed) {
        this.passed = passed;
    }
}
