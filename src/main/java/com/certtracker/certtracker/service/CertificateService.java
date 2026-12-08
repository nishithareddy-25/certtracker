package com.certtracker.certtracker.service;

import com.certtracker.certtracker.dto.CheckResult;
import com.certtracker.certtracker.dto.VerificationResponse;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.security.MessageDigest;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;

@Service
public class CertificateService {

    public VerificationResponse verifyCertificate(
            String issueDate,
            String expiryDate,
            MultipartFile certificateFile) {

        VerificationResponse response
                = new VerificationResponse();

        List<CheckResult> checks
                = new ArrayList<>();

        try {

            CertificateFactory cf
                    = CertificateFactory.getInstance("X.509");

            X509Certificate cert
                    = (X509Certificate) cf.generateCertificate(
                            certificateFile.getInputStream());

            String serialNumber
                    = cert.getSerialNumber().toString();

            String signatureAlgorithm
                    = cert.getSigAlgName();

            byte[] encoded = cert.getEncoded();

            MessageDigest md
                    = MessageDigest.getInstance("SHA-256");

            byte[] digest
                    = md.digest(encoded);

            StringBuilder fingerprint
                    = new StringBuilder();

            for (byte b : digest) {
                fingerprint.append(
                        String.format("%02X:", b)
                );
            }

            if (fingerprint.length() > 0) {
                fingerprint.setLength(
                        fingerprint.length() - 1
                );
            }

            System.out.println("========== CERTIFICATE DETAILS ==========");
            System.out.println("Serial Number : "
                    + serialNumber);

            System.out.println("Signature Algorithm : "
                    + signatureAlgorithm);

            System.out.println("Fingerprint : "
                    + fingerprint);

            checks.add(
                    new CheckResult(
                            "Certificate Format Validation",
                            true
                    )
            );

            checks.add(
                    new CheckResult(
                            "Serial Number Extracted",
                            true
                    )
            );

            checks.add(
                    new CheckResult(
                            "Digital Signature Found",
                            true
                    )
            );

            checks.add(
                    new CheckResult(
                            "Fingerprint Generated",
                            true
                    )
            );

            response.setVerified(true);
            response.setChecks(checks);

        } catch (Exception e) {

            checks.add(
                    new CheckResult(
                            "Invalid Certificate File",
                            false
                    )
            );

            response.setVerified(false);
            response.setChecks(checks);

            e.printStackTrace();
        }

        return response;
    }
}
