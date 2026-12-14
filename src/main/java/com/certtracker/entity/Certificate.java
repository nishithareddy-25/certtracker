package com.certtracker.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@Entity
@Table(name = "certificates")
public class Certificate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String certificateName;
    private String domainName;
    private String issuer;
    private String certificateType;

    private String issueDate;
    private String expiryDate;

    // Exact certificate expiry date and time
    @Column(name = "expiry_date_time")
    private LocalDateTime expiryDateTime;

    private String priority;
    private String notes;
    private String category;

    private String certificateNumber;
    private String issuerName;
    private String holderName;

    private String verificationStatus;
    private String verificationMethod;
    private String signatureAlgorithm;

    @Column(unique = true)
    private String fingerprint;

    // Email notification recipients
    @Column(name = "user_email")
    private String userEmail;

    @Column(name = "it_admin_email")
    private String itAdminEmail;

    @Column(name = "it_head_email")
    private String itHeadEmail;

    // Mobile number notification recipients
    @Column(name = "user_country_code")
    private String userCountryCode;

    @Column(name = "user_phone")
    private String userPhone;

    @Column(name = "it_admin_country_code")
    private String itAdminCountryCode;

    @Column(name = "it_admin_phone")
    private String itAdminPhone;

    @Column(name = "it_head_country_code")
    private String itHeadCountryCode;

    @Column(name = "it_head_phone")
    private String itHeadPhone;

    private LocalDateTime createdAt;

    public Certificate() {
    }

    @PrePersist
    public void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCertificateName() {
        return certificateName;
    }

    public void setCertificateName(String certificateName) {
        this.certificateName = certificateName;
    }

    public String getDomainName() {
        return domainName;
    }

    public void setDomainName(String domainName) {
        this.domainName = domainName;
    }

    public String getIssuer() {
        return issuer;
    }

    public void setIssuer(String issuer) {
        this.issuer = issuer;
    }

    public String getCertificateType() {
        return certificateType;
    }

    public void setCertificateType(String certificateType) {
        this.certificateType = certificateType;
    }

    public String getIssueDate() {
        return issueDate;
    }

    public void setIssueDate(String issueDate) {
        this.issueDate = issueDate;
    }

    public String getExpiryDate() {
        return expiryDate;
    }

    public void setExpiryDate(String expiryDate) {
        this.expiryDate = expiryDate;
    }

    public LocalDateTime getExpiryDateTime() {
        return expiryDateTime;
    }

    public void setExpiryDateTime(LocalDateTime expiryDateTime) {
        this.expiryDateTime = expiryDateTime;
    }

    public String getPriority() {
        return priority;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getCertificateNumber() {
        return certificateNumber;
    }

    public void setCertificateNumber(String certificateNumber) {
        this.certificateNumber = certificateNumber;
    }

    public String getIssuerName() {
        return issuerName;
    }

    public void setIssuerName(String issuerName) {
        this.issuerName = issuerName;
    }

    public String getHolderName() {
        return holderName;
    }

    public void setHolderName(String holderName) {
        this.holderName = holderName;
    }

    public String getVerificationStatus() {
        return verificationStatus;
    }

    public void setVerificationStatus(String verificationStatus) {
        this.verificationStatus = verificationStatus;
    }

    public String getVerificationMethod() {
        return verificationMethod;
    }

    public void setVerificationMethod(String verificationMethod) {
        this.verificationMethod = verificationMethod;
    }

    public String getSignatureAlgorithm() {
        return signatureAlgorithm;
    }

    public void setSignatureAlgorithm(String signatureAlgorithm) {
        this.signatureAlgorithm = signatureAlgorithm;
    }

    public String getFingerprint() {
        return fingerprint;
    }

    public void setFingerprint(String fingerprint) {
        this.fingerprint = fingerprint;
    }

    // Email getters and setters
    public String getUserEmail() {
        return userEmail;
    }

    public void setUserEmail(String userEmail) {
        this.userEmail = userEmail;
    }

    public String getItAdminEmail() {
        return itAdminEmail;
    }

    public void setItAdminEmail(String itAdminEmail) {
        this.itAdminEmail = itAdminEmail;
    }

    public String getItHeadEmail() {
        return itHeadEmail;
    }

    public void setItHeadEmail(String itHeadEmail) {
        this.itHeadEmail = itHeadEmail;
    }

    // Mobile number getters and setters
    public String getUserCountryCode() {
        return userCountryCode;
    }

    public void setUserCountryCode(String userCountryCode) {
        this.userCountryCode = userCountryCode;
    }

    public String getUserPhone() {
        return userPhone;
    }

    public void setUserPhone(String userPhone) {
        this.userPhone = userPhone;
    }

    public String getItAdminCountryCode() {
        return itAdminCountryCode;
    }

    public void setItAdminCountryCode(String itAdminCountryCode) {
        this.itAdminCountryCode = itAdminCountryCode;
    }

    public String getItAdminPhone() {
        return itAdminPhone;
    }

    public void setItAdminPhone(String itAdminPhone) {
        this.itAdminPhone = itAdminPhone;
    }

    public String getItHeadCountryCode() {
        return itHeadCountryCode;
    }

    public void setItHeadCountryCode(String itHeadCountryCode) {
        this.itHeadCountryCode = itHeadCountryCode;
    }

    public String getItHeadPhone() {
        return itHeadPhone;
    }

    public void setItHeadPhone(String itHeadPhone) {
        this.itHeadPhone = itHeadPhone;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    // Days remaining until expiry
    @Transient
    public long getDaysRemaining() {
        if (expiryDate == null || expiryDate.isBlank()) {
            return 0;
        }
        try {
            return ChronoUnit.DAYS.between(
                    LocalDate.now(),
                    LocalDate.parse(expiryDate.trim())
            );
        } catch (Exception e) {
            return 0;
        }
    }

    // Certificate expiry status
    @Transient
    public String getExpiryStatus() {
        if (expiryDate == null || expiryDate.isBlank()) {
            return "UNKNOWN";
        }
        try {
            LocalDate parsed = LocalDate.parse(expiryDate.trim());
            long days = ChronoUnit.DAYS.between(LocalDate.now(), parsed);

            if (days < 0) {
                return "EXPIRED";
            } else if (days <= 7) {
                return "CRITICAL";
            } else if (days <= 15) {
                return "URGENT";
            } else if (days <= 30) {
                return "WARNING";
            } else {
                return "VALID";
            }
        } catch (Exception e) {
            return "UNKNOWN";
        }
    }
}
