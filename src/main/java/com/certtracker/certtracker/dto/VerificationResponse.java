package com.certtracker.certtracker.dto;

import java.util.List;

public class VerificationResponse {

    private boolean verified;
    private List<CheckResult> checks;

    public boolean isVerified() {
        return verified;
    }

    public void setVerified(boolean verified) {
        this.verified = verified;
    }

    public List<CheckResult> getChecks() {
        return checks;
    }

    public void setChecks(List<CheckResult> checks) {
        this.checks = checks;
    }
}
