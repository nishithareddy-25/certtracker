package com.certtracker.repository;

import com.certtracker.entity.ServerMetricHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface ServerMetricHistoryRepository extends JpaRepository<ServerMetricHistory, Long> {

    List<ServerMetricHistory> findByInstanceIdAndMetricNameOrderByTimestampDesc(
            String instanceId, String metricName);

    @Query("SELECT h FROM ServerMetricHistory h WHERE h.instanceId = :instanceId AND h.metricName = :metricName AND h.timestamp >= :since ORDER BY h.timestamp ASC")
    List<ServerMetricHistory> findByInstanceIdAndMetricNameAndTimestampAfter(
            @Param("instanceId") String instanceId,
            @Param("metricName") String metricName,
            @Param("since") Instant since);

    @Query("SELECT h FROM ServerMetricHistory h WHERE h.instanceId = :instanceId AND h.timestamp >= :since ORDER BY h.timestamp ASC")
    List<ServerMetricHistory> findByInstanceIdAndTimestampAfter(
            @Param("instanceId") String instanceId,
            @Param("since") Instant since);

    void deleteByTimestampBefore(Instant before);
}