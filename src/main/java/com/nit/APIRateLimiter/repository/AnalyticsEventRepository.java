package com.nit.APIRateLimiter.repository;

import com.nit.APIRateLimiter.entity.AnalyticsEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface AnalyticsEventRepository extends JpaRepository<AnalyticsEvent, UUID> {
    
    long countByProjectIdAndTimestampAfter(UUID projectId, LocalDateTime after);
    
    long countByProjectIdAndTimestampBetween(UUID projectId, LocalDateTime start, LocalDateTime end);
    
    long countByProjectIdAndIsThrottledTrueAndTimestampAfter(UUID projectId, LocalDateTime after);
    
    long countByProjectIdAndIsThrottledTrueAndTimestampBetween(UUID projectId, LocalDateTime start, LocalDateTime end);
    
    @Query("SELECT COUNT(a) FROM AnalyticsEvent a WHERE a.project.user.id = :userId AND a.timestamp > :after")
    long countByUserIdAndTimestampAfter(@Param("userId") UUID userId, @Param("after") LocalDateTime after);
    
    @Query("SELECT COUNT(a) FROM AnalyticsEvent a WHERE a.project.user.id = :userId AND a.timestamp >= :start AND a.timestamp <= :end")
    long countByUserIdAndTimestampBetween(@Param("userId") UUID userId, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);
    
    @Query("SELECT COUNT(a) FROM AnalyticsEvent a WHERE a.project.user.id = :userId AND a.isThrottled = true AND a.timestamp > :after")
    long countThrottledByUserIdAndTimestampAfter(@Param("userId") UUID userId, @Param("after") LocalDateTime after);
    
    @Query("SELECT COUNT(a) FROM AnalyticsEvent a WHERE a.project.user.id = :userId AND a.isThrottled = true AND a.timestamp >= :start AND a.timestamp <= :end")
    long countThrottledByUserIdAndTimestampBetween(@Param("userId") UUID userId, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT new com.nit.APIRateLimiter.dto.response.RecentAlertResponse(a.endpoint, a.clientIp, COUNT(a), MAX(a.timestamp)) " +
           "FROM AnalyticsEvent a " +
           "WHERE a.project.id = :projectId AND a.isThrottled = true " +
           "GROUP BY a.endpoint, a.clientIp " +
           "ORDER BY MAX(a.timestamp) DESC")
    List<com.nit.APIRateLimiter.dto.response.RecentAlertResponse> findRecentAlerts(@Param("projectId") UUID projectId, Pageable pageable);

    @Modifying
    @Query("DELETE FROM AnalyticsEvent a WHERE a.project.user.id = :userId AND a.timestamp < :before")
    void deleteOlderThanForUser(@Param("userId") UUID userId, @Param("before") LocalDateTime before);
}
