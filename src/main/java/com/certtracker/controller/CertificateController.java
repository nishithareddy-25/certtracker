package com.certtracker.controller;

import com.certtracker.certtracker.dto.VerificationResponse;
import com.certtracker.certtracker.service.CertificateService;
import com.certtracker.certtracker.service.UniversalCertificateVerifier;
import com.certtracker.certtracker.repository.UniversalCertificateRepository;
import com.certtracker.certtracker.repository.CertificateRenewalHistoryRepository;
import com.certtracker.repository.CertificateAlertRepository;
import com.certtracker.service.CertificateExpiryAlertService;
import com.certtracker.entity.CertificateRenewalHistory;
import com.certtracker.entity.Certificate;
import com.certtracker.entity.CertificateAlert;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.time.ZoneId;
import java.time.LocalDateTime;
import java.security.cert.X509Certificate;
import java.util.Locale;

@RestController
@RequestMapping("/api/resources")
@CrossOrigin(origins = "*")
public class CertificateController {

    private static final long MAX_FILE_SIZE = 5 * 1024 * 1024;

    @Autowired
    private CertificateService certificateService;

    @Autowired
    private UniversalCertificateVerifier universalCertificateVerifier;

    @Autowired
    private UniversalCertificateRepository repository;

    @Autowired
    private CertificateAlertRepository alertRepository;

    @Autowired
    private CertificateRenewalHistoryRepository renewalHistoryRepository;

    @Autowired
    private CertificateExpiryAlertService expiryAlertService;

    private Map<String, Object> errorMsg(String message) {
        return Map.of("message", message);
    }

    // HEALTH CHECK
    @GetMapping("/health")
    public ResponseEntity<String> healthCheck() {
        return ResponseEntity.ok(
                "Certificate Monitoring Backend is Running"
        );
    }

    // VALIDATE CERTIFICATE FILE
    private ResponseEntity<?> validateCertificateFile(
            MultipartFile file) {

        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(errorMsg("Certificate file is required."));
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            return ResponseEntity.badRequest()
                    .body(errorMsg("File size must not exceed 5 MB."));
        }

        String filename = file.getOriginalFilename();

        if (filename == null || !filename.contains(".")) {
            return ResponseEntity.badRequest()
                    .body(errorMsg("Invalid certificate filename."));
        }

        String extension = filename.substring(
                filename.lastIndexOf(".") + 1
        ).toLowerCase(Locale.ROOT);

        List<String> allowedFormats = List.of(
                "cer", "crt", "pem", "der",
                "p7b", "p12", "pfx"
        );

        if (!allowedFormats.contains(extension)) {
            return ResponseEntity.badRequest()
                    .body(errorMsg("Unsupported format. Allowed: CER, CRT, PEM, DER, P7B, P12, PFX."));
        }

        return null;
    }

    // EXTRACT CERTIFICATE
    private X509Certificate extractCertificate(
            MultipartFile file,
            String password) throws Exception {

        String filename = file.getOriginalFilename();

        String extension = filename.substring(
                filename.lastIndexOf(".") + 1
        ).toLowerCase(Locale.ROOT);

        switch (extension) {

            case "p12":
            case "pfx":

                if (password == null || password.isBlank()) {
                    throw new IllegalArgumentException(
                            "Password is required for P12/PFX files."
                    );
                }

                return universalCertificateVerifier.verifyPKCS12(
                        file.getInputStream(),
                        password
                );

            case "p7b":

                return universalCertificateVerifier.verifyP7B(
                        file.getInputStream()
                );

            case "cer":
            case "crt":
            case "pem":
            case "der":

                return universalCertificateVerifier.verify(
                        file.getInputStream()
                );

            default:

                throw new IllegalArgumentException(
                        "Unsupported certificate format."
                );
        }
    }

    // GET CERTIFICATE DETAILS
    private Map<String, Object> getCertificateDetails(
            X509Certificate cert) throws Exception {

        Map<String, Object> details = new LinkedHashMap<>();

        String serialNumber
                = universalCertificateVerifier.getSerialNumber(cert);

        String issuer
                = universalCertificateVerifier.getIssuer(cert);

        String subject
                = universalCertificateVerifier.getSubject(cert);

        String signatureAlgorithm
                = universalCertificateVerifier.getSignatureAlgorithm(cert);

        String fingerprint
                = universalCertificateVerifier.getFingerprint(cert);

        SimpleDateFormat dateFormat
                = new SimpleDateFormat("yyyy-MM-dd");

        String issueDate = dateFormat.format(cert.getNotBefore());
        String expiryDate = dateFormat.format(cert.getNotAfter());

        LocalDateTime expiryDateTime
                = cert.getNotAfter().toInstant()
                        .atZone(ZoneId.systemDefault())
                        .toLocalDateTime();

        Date today = new Date();

        String validityStatus;

        if (today.before(cert.getNotBefore())) {
            validityStatus = "Not Yet Valid";
        } else if (today.after(cert.getNotAfter())) {
            validityStatus = "Expired";
        } else {
            validityStatus = "Valid";
        }

        details.put("serialNumber", serialNumber);
        details.put("issuer", issuer);
        details.put("subject", subject);
        details.put("signatureAlgorithm", signatureAlgorithm);
        details.put("fingerprint", fingerprint);
        details.put("issueDate", issueDate);
        details.put("expiryDate", expiryDate);
        details.put("expiryDateTime", expiryDateTime);
        details.put("validityStatus", validityStatus);

        return details;
    }

    // GET ALL REGISTERED CERTIFICATES
    @GetMapping("/certificates")
    public ResponseEntity<List<Certificate>> getAllCertificates() {

        List<Certificate> certificates = repository.findAll();

        return ResponseEntity.ok(certificates);
    }

    // EXISTING SSL VERIFICATION API
    @PostMapping(
            value = "/verify/ssl",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<?> verifyCertificate(
            @RequestParam("issueDate") String issueDate,
            @RequestParam("expiryDate") String expiryDate,
            @RequestParam("certificateFile") MultipartFile certificateFile
    ) {

        if (issueDate == null || issueDate.isBlank()) {
            return ResponseEntity.badRequest()
                    .body(errorMsg("Issue date is required"));
        }

        if (expiryDate == null || expiryDate.isBlank()) {
            return ResponseEntity.badRequest()
                    .body(errorMsg("Expiry date is required"));
        }

        try {
            LocalDate parsedIssue = LocalDate.parse(issueDate.trim());
            LocalDate parsedExpiry = LocalDate.parse(expiryDate.trim());
            if (parsedExpiry.isBefore(parsedIssue)) {
                return ResponseEntity.badRequest()
                        .body(errorMsg("Expiry date cannot be earlier than issue date."));
            }
        } catch (Exception e) {
            return ResponseEntity.badRequest()
                    .body(errorMsg("Dates must be in valid yyyy-MM-dd format."));
        }

        ResponseEntity<?> validation
                = validateCertificateFile(certificateFile);

        if (validation != null) {
            return validation;
        }

        try {

            VerificationResponse result
                    = certificateService.verifyCertificate(
                            issueDate,
                            expiryDate,
                            certificateFile
                    );

            return ResponseEntity.ok(result);

        } catch (Exception e) {

            return ResponseEntity.badRequest()
                    .body(errorMsg("SSL verification failed: " + e.getMessage()));
        }
    }

    // UNIVERSAL CERTIFICATE VERIFICATION & UPLOAD API
    @PostMapping(
            value = {"/verify/certificate", "/certificates/upload"},
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<?> verifyUniversalCertificate(
            @RequestParam("certificateFile") MultipartFile certificateFile,
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "certificateType", required = false) String certificateType,
            @RequestParam(value = "userEmail", required = false) String userEmail,
            @RequestParam(value = "itAdminEmail", required = false) String itAdminEmail,
            @RequestParam(value = "itHeadEmail", required = false) String itHeadEmail,
            @RequestParam(value = "userCountryCode", required = false) String userCountryCode,
            @RequestParam(value = "userPhone", required = false) String userPhone,
            @RequestParam(value = "itAdminCountryCode", required = false) String itAdminCountryCode,
            @RequestParam(value = "itAdminPhone", required = false) String itAdminPhone,
            @RequestParam(value = "itHeadCountryCode", required = false) String itHeadCountryCode,
            @RequestParam(value = "itHeadPhone", required = false) String itHeadPhone,
            @RequestParam(value = "password", required = false) String password
    ) {

        ResponseEntity<?> validation
                = validateCertificateFile(certificateFile);

        if (validation != null) {
            return validation;
        }

        // VALIDATE THREE EMAIL ADDRESSES
        userEmail = userEmail == null
                ? "" : userEmail.trim().toLowerCase(Locale.ROOT);

        itAdminEmail = itAdminEmail == null
                ? "" : itAdminEmail.trim().toLowerCase(Locale.ROOT);

        itHeadEmail = itHeadEmail == null
                ? "" : itHeadEmail.trim().toLowerCase(Locale.ROOT);

        if (userEmail.isBlank()
                || itAdminEmail.isBlank()
                || itHeadEmail.isBlank()) {

            return ResponseEntity.badRequest()
                    .body(errorMsg("All three email addresses are required."));
        }

        String emailRegex
                = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$";

        if (!userEmail.matches(emailRegex)
                || !itAdminEmail.matches(emailRegex)
                || !itHeadEmail.matches(emailRegex)) {

            return ResponseEntity.badRequest()
                    .body(errorMsg("Please enter valid email addresses."));
        }

        if (userEmail.equals(itAdminEmail)
                || userEmail.equals(itHeadEmail)
                || itAdminEmail.equals(itHeadEmail)) {

            return ResponseEntity.badRequest()
                    .body(errorMsg("Please enter three different email addresses."));
        }

        // VALIDATE COUNTRY CODES
        userCountryCode = userCountryCode == null
                ? "" : userCountryCode.trim();

        itAdminCountryCode = itAdminCountryCode == null
                ? "" : itAdminCountryCode.trim();

        itHeadCountryCode = itHeadCountryCode == null
                ? "" : itHeadCountryCode.trim();

        // VALIDATE PHONE NUMBERS
        userPhone = userPhone == null
                ? "" : userPhone.trim();

        itAdminPhone = itAdminPhone == null
                ? "" : itAdminPhone.trim();

        itHeadPhone = itHeadPhone == null
                ? "" : itHeadPhone.trim();

        String phoneRegex = "^[0-9]{10}$";
        String countryCodeRegex = "^\\+[0-9]{1,3}$";

        if (!userPhone.matches(phoneRegex)
                || !itAdminPhone.matches(phoneRegex)
                || !itHeadPhone.matches(phoneRegex)) {

            return ResponseEntity.badRequest()
                    .body(errorMsg("All three phone numbers must contain exactly 10 digits."));
        }

        if (!userCountryCode.matches(countryCodeRegex)
                || !itAdminCountryCode.matches(countryCodeRegex)
                || !itHeadCountryCode.matches(countryCodeRegex)) {

            return ResponseEntity.badRequest()
                    .body(errorMsg("Please select valid country codes."));
        }

        try {

            X509Certificate cert
                    = extractCertificate(certificateFile, password);

            if (cert.getNotAfter().before(cert.getNotBefore())) {
                return ResponseEntity.badRequest()
                        .body(errorMsg("Invalid certificate: expiry date precedes issue date."));
            }

            Map<String, Object> details
                    = getCertificateDetails(cert);

            String fingerprint
                    = (String) details.get("fingerprint");

            // DUPLICATE FINGERPRINT CHECK
            if (repository.existsByFingerprint(fingerprint)) {

                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(errorMsg("Duplicate certificate detected. This certificate is already registered."));
            }

            Certificate certificate = new Certificate();

            certificate.setCertificateName(
                    certificateFile.getOriginalFilename()
            );

            certificate.setCertificateType(
                    certificateType != null && !certificateType.isBlank()
                    ? certificateType
                    : "X.509"
            );

            certificate.setCertificateNumber(
                    (String) details.get("serialNumber")
            );

            certificate.setIssuer(
                    (String) details.get("issuer")
            );

            certificate.setIssuerName(
                    (String) details.get("issuer")
            );

            certificate.setHolderName(
                    (String) details.get("subject")
            );

            certificate.setIssueDate(
                    (String) details.get("issueDate")
            );

            certificate.setExpiryDate(
                    (String) details.get("expiryDate")
            );

            certificate.setExpiryDateTime(
                    (LocalDateTime) details.get("expiryDateTime")
            );

            certificate.setVerificationStatus(
                    (String) details.get("validityStatus")
            );

            certificate.setVerificationMethod("X.509");

            certificate.setSignatureAlgorithm(
                    (String) details.get("signatureAlgorithm")
            );

            certificate.setFingerprint(fingerprint);
            certificate.setCategory(
                    category != null && !category.isBlank()
                    ? category.trim()
                    : "Certificate"
            );

            // SAVE EMAIL ADDRESSES
            certificate.setUserEmail(userEmail);
            certificate.setItAdminEmail(itAdminEmail);
            certificate.setItHeadEmail(itHeadEmail);

            // SAVE COUNTRY CODES AND PHONE NUMBERS
            certificate.setUserCountryCode(userCountryCode);
            certificate.setUserPhone(userPhone);

            certificate.setItAdminCountryCode(itAdminCountryCode);
            certificate.setItAdminPhone(itAdminPhone);

            certificate.setItHeadCountryCode(itHeadCountryCode);
            certificate.setItHeadPhone(itHeadPhone);

            Certificate savedCertificate
                    = repository.save(certificate);

            // CREATE CERTIFICATE ALERT ON UPLOAD
            try {
                CertificateAlert uploadAlert = new CertificateAlert();
                uploadAlert.setCertificateId(savedCertificate.getId());
                uploadAlert.setCertificateName(savedCertificate.getCertificateName());
                uploadAlert.setAlertLevel("INFO");
                uploadAlert.setStatus("OPEN");
                uploadAlert.setAcknowledged(false);
                uploadAlert.setCreatedAt(LocalDateTime.now());
                uploadAlert.setMessage(
                        "Certificate uploaded: " + savedCertificate.getCertificateName()
                        + " (Expiry: " + savedCertificate.getExpiryDate()
                        + ", Status: " + savedCertificate.getVerificationStatus() + ")"
                );
                alertRepository.save(uploadAlert);
            } catch (Exception ignoredAlertEx) {
                // Keep certificate upload successful even if alert save encounters an issue
            }

            Map<String, Object> result = new LinkedHashMap<>();

            result.put(
                    "message",
                    "Certificate verified and saved successfully"
            );

            result.put("databaseId", savedCertificate.getId());

            result.put(
                    "certificateName",
                    savedCertificate.getCertificateName()
            );

            result.put(
                    "certificateType",
                    savedCertificate.getCertificateType()
            );

            // RETURN EMAIL DETAILS
            result.put("userEmail", savedCertificate.getUserEmail());
            result.put("itAdminEmail", savedCertificate.getItAdminEmail());
            result.put("itHeadEmail", savedCertificate.getItHeadEmail());

            // RETURN PHONE DETAILS
            result.put("userCountryCode", savedCertificate.getUserCountryCode());
            result.put("userPhone", savedCertificate.getUserPhone());

            result.put("itAdminCountryCode", savedCertificate.getItAdminCountryCode());
            result.put("itAdminPhone", savedCertificate.getItAdminPhone());

            result.put("itHeadCountryCode", savedCertificate.getItHeadCountryCode());
            result.put("itHeadPhone", savedCertificate.getItHeadPhone());

            result.putAll(details);

            return ResponseEntity.ok(result);

        } catch (Exception e) {

            return ResponseEntity.badRequest()
                    .body(errorMsg("Certificate verification failed: "
                            + e.getMessage()));
        }
    }

    // RENEW CERTIFICATE API
    @Transactional
    @PutMapping(
            value = "/certificates/{id}/renew",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<?> renewCertificate(
            @PathVariable Long id,
            @RequestParam("certificateFile") MultipartFile certificateFile,
            @RequestParam(value = "password", required = false) String password
    ) {

        ResponseEntity<?> validation
                = validateCertificateFile(certificateFile);

        if (validation != null) {
            return validation;
        }

        try {

            Certificate existingCertificate
                    = repository.findById(id).orElse(null);

            if (existingCertificate == null) {
                return ResponseEntity.notFound().build();
            }

            X509Certificate newCert
                    = extractCertificate(certificateFile, password);

            Date today = new Date();

            if (today.before(newCert.getNotBefore())
                    || today.after(newCert.getNotAfter())) {

                return ResponseEntity.badRequest()
                        .body(errorMsg("New certificate is not currently valid."));
            }

            Map<String, Object> details
                    = getCertificateDetails(newCert);

            String fingerprint
                    = (String) details.get("fingerprint");

            if (repository.existsByFingerprintAndIdNot(fingerprint, id)) {

                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(errorMsg("This certificate is already registered under another record."));
            }

            // SAVE OLD CERTIFICATE DETAILS
            CertificateRenewalHistory history
                    = new CertificateRenewalHistory();

            history.setCertificateId(id);

            history.setCertificateName(
                    existingCertificate.getCertificateName()
            );

            history.setOldFingerprint(
                    existingCertificate.getFingerprint()
            );

            history.setOldSerialNumber(
                    existingCertificate.getCertificateNumber()
            );

            history.setOldIssueDate(
                    existingCertificate.getIssueDate()
            );

            history.setOldExpiryDate(
                    existingCertificate.getExpiryDate()
            );

            // SAVE NEW CERTIFICATE DETAILS IN HISTORY
            history.setNewFingerprint(fingerprint);

            history.setNewSerialNumber(
                    (String) details.get("serialNumber")
            );

            history.setNewIssueDate(
                    (String) details.get("issueDate")
            );

            history.setNewExpiryDate(
                    (String) details.get("expiryDate")
            );

            renewalHistoryRepository.save(history);

            // UPDATE EXISTING CERTIFICATE
            existingCertificate.setCertificateName(
                    certificateFile.getOriginalFilename()
            );

            existingCertificate.setCertificateNumber(
                    (String) details.get("serialNumber")
            );

            existingCertificate.setIssuer(
                    (String) details.get("issuer")
            );

            existingCertificate.setIssuerName(
                    (String) details.get("issuer")
            );

            existingCertificate.setHolderName(
                    (String) details.get("subject")
            );

            existingCertificate.setIssueDate(
                    (String) details.get("issueDate")
            );

            existingCertificate.setExpiryDate(
                    (String) details.get("expiryDate")
            );

            existingCertificate.setExpiryDateTime(
                    (LocalDateTime) details.get("expiryDateTime")
            );

            existingCertificate.setVerificationStatus("Valid");
            existingCertificate.setVerificationMethod("X.509");

            existingCertificate.setSignatureAlgorithm(
                    (String) details.get("signatureAlgorithm")
            );

            existingCertificate.setFingerprint(fingerprint);

            Certificate savedCertificate
                    = repository.save(existingCertificate);

            // MARK OLD ALERTS AS RENEWED
            List<CertificateAlert> alerts
                    = alertRepository.findAll();

            for (CertificateAlert alert : alerts) {

                if (alert.getCertificateId() != null
                        && alert.getCertificateId().equals(id)) {

                    alert.setRenewalStatus("RENEWED");
                    alert.setRenewedAt(LocalDateTime.now());
                    alert.setStatus("RENEWED");

                    alertRepository.save(alert);
                }
            }

            Map<String, Object> result = new LinkedHashMap<>();

            result.put(
                    "message",
                    "Certificate renewed and history saved successfully"
            );

            result.put("databaseId", savedCertificate.getId());

            result.put(
                    "certificateName",
                    savedCertificate.getCertificateName()
            );

            result.putAll(details);
            result.put("renewalStatus", "RENEWED");

            return ResponseEntity.ok(result);

        } catch (Exception e) {

            return ResponseEntity.badRequest()
                    .body(errorMsg("Certificate renewal failed: "
                            + e.getMessage()));
        }
    }

    // VERIFY SINGLE CERTIFICATE STATUS & TRIGGER EXPIRY CHECK
    @PostMapping("/certificates/{id}/verify")
    public ResponseEntity<?> verifySingleCertificate(@PathVariable Long id) {
        Certificate cert = repository.findById(id).orElse(null);
        if (cert == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(errorMsg("Certificate not found."));
        }
        String status = cert.getExpiryStatus();
        if ("EXPIRED".equals(status)) {
            cert.setVerificationStatus("Expired");
        } else if (!"UNKNOWN".equals(status)) {
            cert.setVerificationStatus("Valid");
        }
        Certificate saved = repository.save(cert);
        expiryAlertService.checkCertificateExpiry();
        return ResponseEntity.ok(saved);
    }

    // GLOBAL CERTIFICATE CHECK-ALL
    @PostMapping("/certificates/check-all")
    public ResponseEntity<?> checkAllCertificates() {
        List<Certificate> all = repository.findAll();
        for (Certificate cert : all) {
            String status = cert.getExpiryStatus();
            if ("EXPIRED".equals(status)) {
                cert.setVerificationStatus("Expired");
            } else if (!"UNKNOWN".equals(status)) {
                cert.setVerificationStatus("Valid");
            }
        }
        repository.saveAll(all);
        expiryAlertService.checkCertificateExpiry();
        return ResponseEntity.ok(Map.of(
                "message", "Global certificate verification completed.",
                "checked", all.size()
        ));
    }

    // DELETE CERTIFICATE
    @DeleteMapping("/certificates/{id}")
    public ResponseEntity<?> deleteCertificate(@PathVariable Long id) {
        if (!repository.existsById(id)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(errorMsg("Certificate not found."));
        }
        repository.deleteById(id);
        return ResponseEntity.ok(Map.of("message", "Certificate deleted successfully."));
    }

    // GET CERTIFICATE RENEWAL HISTORY
    @GetMapping({"/certificates/{id}/renewal-history", "/certificates/{id}/history"})
    public ResponseEntity<?> getRenewalHistory(
            @PathVariable Long id) {

        if (!repository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(
                renewalHistoryRepository
                        .findByCertificateIdOrderByRenewedAtDesc(id)
        );
    }

    // GET ALL CERTIFICATE ALERTS
    @GetMapping("/alerts")
    public ResponseEntity<List<CertificateAlert>> getAllAlerts() {

        return ResponseEntity.ok(
                alertRepository.findAll()
        );
    }
}
