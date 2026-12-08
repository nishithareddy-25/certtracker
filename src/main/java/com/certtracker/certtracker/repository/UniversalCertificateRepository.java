package com.certtracker.certtracker.repository;

import com.certtracker.entity.Certificate;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UniversalCertificateRepository
        extends JpaRepository<Certificate, Long> {

    boolean existsByFingerprint(String fingerprint);

    Optional<Certificate> findByFingerprint(String fingerprint);

    boolean existsByFingerprintAndIdNot(
            String fingerprint,
            Long id
    );
}
