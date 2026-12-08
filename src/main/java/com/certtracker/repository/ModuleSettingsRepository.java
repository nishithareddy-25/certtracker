package com.certtracker.repository;

import com.certtracker.entity.ModuleSettings;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ModuleSettingsRepository
        extends JpaRepository<ModuleSettings, Long> {

    List<ModuleSettings> findAllByUser_Id(Long userId);

    Optional<ModuleSettings> findByUser_IdAndModuleName(
            Long userId,
            String moduleName
    );
}
