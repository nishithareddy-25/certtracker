package com.certtracker.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "certificate_renewal_history")
public class CertificateRenewalHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long certificateId;

    private String certificateName;

    private String oldFingerprint;
    private String newFingerprint;

    private String oldSerialNumber;
    private String newSerialNumber;

    private String oldIssueDate;
    private String oldExpiryDate;

    private String newIssueDate;
    private String newExpiryDate;

    private LocalDateTime renewedAt;

    public CertificateRenewalHistory() {
    }

    @PrePersist
    public void onCreate() {
        if (renewedAt == null) {
            renewedAt = LocalDateTime.now();
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCertificateId() {
        return certificateId;
    }

    public void setCertificateId(Long certificateId) {
        this.certificateId = certificateId;
    }

    public String getCertificateName() {
        return certificateName;
    }

    public void setCertificateName(String certificateName) {
        this.certificateName = certificateName;
    }

    public String getOldFingerprint() {
        return oldFingerprint;
    }

    public void setOldFingerprint(String oldFingerprint) {
        this.oldFingerprint = oldFingerprint;
    }

    public String getNewFingerprint() {
        return newFingerprint;
    }

    public void setNewFingerprint(String newFingerprint) {
        this.newFingerprint = newFingerprint;
    }

    public String getOldSerialNumber() {
        return oldSerialNumber;
    }

    public void setOldSerialNumber(String oldSerialNumber) {
        this.oldSerialNumber = oldSerialNumber;
    }

    public String getNewSerialNumber() {
        return newSerialNumber;
    }

    public void setNewSerialNumber(String newSerialNumber) {
        this.newSerialNumber = newSerialNumber;
    }

    public String getOldIssueDate() {
        return oldIssueDate;
    }

    public void setOldIssueDate(String oldIssueDate) {
        this.oldIssueDate = oldIssueDate;
    }

    public String getOldExpiryDate() {
        return oldExpiryDate;
    }

    public void setOldExpiryDate(String oldExpiryDate) {
        this.oldExpiryDate = oldExpiryDate;
    }

    public String getNewIssueDate() {
        return newIssueDate;
    }

    public void setNewIssueDate(String newIssueDate) {
        this.newIssueDate = newIssueDate;
    }

    public String getNewExpiryDate() {
        return newExpiryDate;
    }

    public void setNewExpiryDate(String newExpiryDate) {
        this.newExpiryDate = newExpiryDate;
    }

    public LocalDateTime getRenewedAt() {
        return renewedAt;
    }

    public void setRenewedAt(LocalDateTime renewedAt) {
        this.renewedAt = renewedAt;
    }
}
