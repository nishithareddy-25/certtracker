package com.certtracker.repository;

import com.certtracker.entity.ServerNode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ServerNodeRepository extends JpaRepository<ServerNode, Long> {
    boolean existsByIpAddressIgnoreCase(String ipAddress);
}
