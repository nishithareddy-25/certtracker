package com.certtracker.repository;

import com.certtracker.entity.Website;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WebsiteRepository
        extends JpaRepository<Website, Long> {
    boolean existsByUrlIgnoreCase(String url);
}
