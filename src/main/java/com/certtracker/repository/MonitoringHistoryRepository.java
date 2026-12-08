package com.certtracker.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.certtracker.entity.MonitoringHistory;

@Repository
public interface MonitoringHistoryRepository
        extends JpaRepository<MonitoringHistory, Long> {

    List<MonitoringHistory> findAllByOrderByRecordedAtDesc();

    List<MonitoringHistory> findByModuleOrderByRecordedAtDesc(
            String module);

    List<MonitoringHistory> findByModuleAndResourceIdOrderByRecordedAtDesc(
            String module, Long resourceId);

    MonitoringHistory findTopByModuleAndResourceIdOrderByRecordedAtDesc(
            String module, Long resourceId);
}
