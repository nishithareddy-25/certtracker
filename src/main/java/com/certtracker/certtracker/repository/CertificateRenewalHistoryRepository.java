package com.certtracker.certtracker.repository;

import com.certtracker.entity.CertificateRenewalHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CertificateRenewalHistoryRepository
        extends JpaRepository<CertificateRenewalHistory, Long> {

    List<CertificateRenewalHistory>
            findByCertificateIdOrderByRenewedAtDesc(Long certificateId);
}
