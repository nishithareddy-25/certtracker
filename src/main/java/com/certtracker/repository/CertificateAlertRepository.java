package com.certtracker.repository;

import com.certtracker.entity.CertificateAlert;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface CertificateAlertRepository
        extends JpaRepository<CertificateAlert, Long> {

    boolean existsByCertificateIdAndAlertLevelAndExpiryDate(
            Long certificateId,
            String alertLevel,
            LocalDate expiryDate
    );

    Optional<CertificateAlert>
            findFirstByCertificateIdAndExpiryDateOrderByCreatedAtDesc(
                    Long certificateId,
                    LocalDate expiryDate
            );

    // Get all alerts for a certificate
    List<CertificateAlert> findByCertificateId(Long certificateId);

    // Get alerts by renewal status
    List<CertificateAlert> findByRenewalStatus(String renewalStatus);
}
