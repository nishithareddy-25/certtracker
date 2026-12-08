package com.certtracker.certtracker.service;

import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.Collection;
import java.util.Enumeration;

@Service
public class UniversalCertificateVerifier {

    // Verify normal X.509 certificates: CER, CRT, PEM, DER
    public X509Certificate verify(InputStream inputStream)
            throws Exception {

        CertificateFactory factory
                = CertificateFactory.getInstance("X.509");

        return (X509Certificate) factory.generateCertificate(inputStream);
    }

    // Verify P7B certificates
    public X509Certificate verifyP7B(InputStream inputStream)
            throws Exception {

        CertificateFactory factory
                = CertificateFactory.getInstance("X.509");

        Collection<? extends Certificate> certificates
                = factory.generateCertificates(inputStream);

        if (certificates.isEmpty()) {
            throw new IllegalArgumentException(
                    "No certificates found in P7B file."
            );
        }

        // Prefer a non-CA certificate when available
        for (Certificate certificate : certificates) {
            X509Certificate x509 = (X509Certificate) certificate;

            if (x509.getBasicConstraints() == -1) {
                return x509;
            }
        }

        return (X509Certificate) certificates.iterator().next();
    }

    // Verify password-protected P12 / PFX files
    public X509Certificate verifyPKCS12(
            InputStream inputStream,
            String password) throws Exception {

        if (password == null) {
            throw new IllegalArgumentException(
                    "P12/PFX password is required."
            );
        }

        KeyStore keyStore = KeyStore.getInstance("PKCS12");

        keyStore.load(inputStream, password.toCharArray());

        Enumeration<String> aliases = keyStore.aliases();

        while (aliases.hasMoreElements()) {

            String alias = aliases.nextElement();

            Certificate certificate
                    = keyStore.getCertificate(alias);

            if (certificate instanceof X509Certificate) {

                return (X509Certificate) certificate;
            }
        }

        throw new IllegalArgumentException(
                "No X.509 certificate found in P12/PFX file."
        );
    }

    public String getSerialNumber(X509Certificate certificate) {
        return certificate.getSerialNumber()
                .toString(16).toUpperCase();
    }

    public String getIssuer(X509Certificate certificate) {
        return certificate.getIssuerX500Principal().getName();
    }

    public String getSubject(X509Certificate certificate) {
        return certificate.getSubjectX500Principal().getName();
    }

    public String getSignatureAlgorithm(X509Certificate certificate) {
        return certificate.getSigAlgName();
    }

    public String getFingerprint(X509Certificate certificate)
            throws Exception {

        byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(certificate.getEncoded());

        return java.util.HexFormat.of()
                .withUpperCase()
                .formatHex(digest);
    }
}
