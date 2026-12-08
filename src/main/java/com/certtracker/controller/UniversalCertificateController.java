package com.certtracker.controller;

import com.certtracker.certtracker.service.UniversalCertificateVerifier;
import com.certtracker.certtracker.repository.UniversalCertificateRepository;
import com.certtracker.entity.Certificate;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/universal-resources")
@CrossOrigin(origins = "*")
public class UniversalCertificateController {

    @Autowired
    private UniversalCertificateVerifier verifier;

    @Autowired
    private UniversalCertificateRepository repository;

    // Verify and save certificate
    @PostMapping(
            value = "/verify/certificate",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<?> verifyCertificate(
            @RequestParam("certificateFile") MultipartFile certificateFile,
            @RequestParam(value = "certificateType", required = false) String certificateType) {

        if (certificateFile == null || certificateFile.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body("Certificate file is required");
        }

        try {
            var cert = verifier.verify(certificateFile.getInputStream());

            Date today = new Date();
            String status;

            if (today.before(cert.getNotBefore())) {
                status = "Not Yet Valid";
            } else if (today.after(cert.getNotAfter())) {
                status = "Expired";
            } else {
                status = "Valid";
            }

            String serialNumber = verifier.getSerialNumber(cert);
            String issuer = verifier.getIssuer(cert);
            String subject = verifier.getSubject(cert);
            String signatureAlgorithm
                    = verifier.getSignatureAlgorithm(cert);
            String fingerprint = verifier.getFingerprint(cert);

            SimpleDateFormat dateFormat
                    = new SimpleDateFormat("yyyy-MM-dd");

            String issueDate
                    = dateFormat.format(cert.getNotBefore());
            String expiryDate
                    = dateFormat.format(cert.getNotAfter());

            Certificate certificate = new Certificate();

            certificate.setCertificateName(
                    certificateFile.getOriginalFilename());

            certificate.setCertificateType(
                    certificateType != null && !certificateType.isBlank()
                    ? certificateType
                    : "X.509");

            certificate.setCertificateNumber(serialNumber);
            certificate.setIssuer(issuer);
            certificate.setIssuerName(issuer);
            certificate.setHolderName(subject);
            certificate.setIssueDate(issueDate);
            certificate.setExpiryDate(expiryDate);
            certificate.setVerificationStatus(status);
            certificate.setVerificationMethod("X.509");
            certificate.setSignatureAlgorithm(signatureAlgorithm);
            certificate.setFingerprint(fingerprint);
            certificate.setCategory("Certificate");

            Certificate savedCertificate
                    = repository.save(certificate);

            Map<String, Object> result = new LinkedHashMap<>();

            result.put("message",
                    "Certificate verified and saved successfully");
            result.put("databaseId", savedCertificate.getId());
            result.put("certificateName",
                    savedCertificate.getCertificateName());
            result.put("certificateType",
                    savedCertificate.getCertificateType());
            result.put("serialNumber", serialNumber);
            result.put("issuer", issuer);
            result.put("subject", subject);
            result.put("signatureAlgorithm", signatureAlgorithm);
            result.put("fingerprint", fingerprint);
            result.put("issueDate", issueDate);
            result.put("expiryDate", expiryDate);
            result.put("validityStatus", status);

            return ResponseEntity.ok(result);

        } catch (Exception e) {
            return ResponseEntity.badRequest()
                    .body("Certificate verification failed: "
                            + e.getMessage());
        }
    }

    // Get all certificate reports
    @GetMapping("/reports")
    public ResponseEntity<List<Certificate>> getCertificateReports() {

        List<Certificate> certificates = repository.findAll();

        return ResponseEntity.ok(certificates);
    }

    // Get a single certificate report by ID
    @GetMapping("/reports/{id}")
    public ResponseEntity<?> getCertificateReportById(
            @PathVariable Long id) {

        return repository.findById(id)
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
