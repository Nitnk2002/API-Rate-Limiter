package com.nit.APIRateLimiter.service;

import com.nit.APIRateLimiter.dto.response.AnalyticsOverviewResponse;
import com.nit.APIRateLimiter.dto.response.TimeseriesResponse;
import com.nit.APIRateLimiter.dto.response.TopClientResponse;
import com.nit.APIRateLimiter.dto.response.RecentAlertResponse;
import com.nit.APIRateLimiter.entity.AnalyticsEvent;
import com.nit.APIRateLimiter.repository.AnalyticsEventRepository;
import com.nit.APIRateLimiter.repository.ApiKeyRepository;
import com.nit.APIRateLimiter.repository.ProjectRepository;
import com.nit.APIRateLimiter.repository.RateLimitRuleRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class AnalyticsService {

    private final AnalyticsEventRepository analyticsEventRepository;
    private final ProjectRepository projectRepository;
    private final RateLimitRuleRepository ruleRepository;
    private final ApiKeyRepository apiKeyRepository;
    private final AlertService alertService;
    private final EntityManager entityManager;

    public AnalyticsService(AnalyticsEventRepository analyticsEventRepository,
                            ProjectRepository projectRepository,
                            RateLimitRuleRepository ruleRepository,
                            ApiKeyRepository apiKeyRepository,
                            AlertService alertService,
                            EntityManager entityManager) {
        this.analyticsEventRepository = analyticsEventRepository;
        this.projectRepository = projectRepository;
        this.ruleRepository = ruleRepository;
        this.apiKeyRepository = apiKeyRepository;
        this.alertService = alertService;
        this.entityManager = entityManager;
    }

    public AnalyticsOverviewResponse getOverview(UUID userId, UUID projectId, LocalDateTime fromTime, LocalDateTime toTime) {
        LocalDateTime end = toTime != null ? toTime : LocalDateTime.now();
        LocalDateTime start = fromTime != null ? fromTime : end.minusHours(24);
        
        long durationMillis = java.time.Duration.between(start, end).toMillis();
        LocalDateTime previousStart = start.minus(java.time.Duration.ofMillis(durationMillis));
        LocalDateTime previousEnd = start;

        long currentRequests = 0;
        long currentThrottled = 0;
        long previousRequests = 0;
        long activeKeys = 0;
        long activeRules = 0;

        if (projectId != null) {
            currentRequests = analyticsEventRepository.countByProjectIdAndTimestampBetween(projectId, start, end);
            currentThrottled = analyticsEventRepository.countByProjectIdAndIsThrottledTrueAndTimestampBetween(projectId, start, end);
            previousRequests = analyticsEventRepository.countByProjectIdAndTimestampBetween(projectId, previousStart, previousEnd);
            activeRules = ruleRepository.countByProjectId(projectId);
        } else {
            currentRequests = analyticsEventRepository.countByUserIdAndTimestampBetween(userId, start, end);
            currentThrottled = analyticsEventRepository.countThrottledByUserIdAndTimestampBetween(userId, start, end);
            previousRequests = analyticsEventRepository.countByUserIdAndTimestampBetween(userId, previousStart, previousEnd);
            activeKeys = apiKeyRepository.countByUserIdAndIsActiveTrue(userId);
        }

        double throttleRate = currentRequests > 0 ? ((double) currentThrottled / currentRequests) * 100 : 0.0;
        double delta = previousRequests > 0 ? ((double) (currentRequests - previousRequests) / previousRequests) * 100 : 0.0;

        return AnalyticsOverviewResponse.builder()
                .totalRequests(currentRequests)
                .throttledCount(currentThrottled)
                .throttleRate(throttleRate)
                .activeKeys(activeKeys)
                .activeRules(activeRules)
                .peakRps(calculatePeakRps(projectId, start))
                .deltaVsYesterday(delta)
                .build();
    }

    private long calculatePeakRps(UUID projectId, LocalDateTime after) {
        // Placeholder for peak RPS calculation logic
        return 0;
    }

    public List<TimeseriesResponse> getTimeseries(UUID projectId, LocalDateTime from, LocalDateTime to, String interval) {
        String formatStr = switch (interval.toUpperCase()) {
            case "DAY", "WEEK" -> "%Y-%m-%d 00:00:00";
            default -> "%Y-%m-%d %H:00:00";
        };

        String sql = """
            SELECT CAST(DATE_FORMAT(timestamp, :fmt) AS DATETIME) as ts, 
                   COUNT(*) as reqs, 
                   SUM(CASE WHEN is_throttled THEN 1 ELSE 0 END) as throttled 
            FROM analytics_events 
            WHERE project_id = :projectId AND timestamp >= :fromTime AND timestamp <= :toTime 
            GROUP BY ts ORDER BY ts
            """;

        Query query = entityManager.createNativeQuery(sql);
        query.setParameter("fmt", formatStr);
        query.setParameter("projectId", projectId);
        query.setParameter("fromTime", from);
        query.setParameter("toTime", to);

        List<Object[]> results = query.getResultList();
        List<TimeseriesResponse> timeseries = new ArrayList<>();

        for (Object[] row : results) {
            LocalDateTime tsTime;
            if (row[0] instanceof Timestamp) {
                tsTime = ((Timestamp) row[0]).toLocalDateTime();
            } else if (row[0] instanceof LocalDateTime) {
                tsTime = (LocalDateTime) row[0];
            } else if (row[0] instanceof String) {
                tsTime = Timestamp.valueOf((String) row[0]).toLocalDateTime();
            } else {
                continue; // Cannot parse date
            }

            long reqs = ((Number) row[1]).longValue();
            long throttled = ((Number) row[2]).longValue();
            
            timeseries.add(TimeseriesResponse.builder()
                    .timestamp(tsTime)
                    .requests(reqs)
                    .throttled(throttled)
                    .build());
        }

        return timeseries;
    }

    public List<TopClientResponse> getTopClients(UUID projectId, int limit) {
        String sql = """
            SELECT client_ip, 
                   COUNT(*) as total, 
                   SUM(CASE WHEN is_throttled THEN 1 ELSE 0 END) as throttled 
            FROM analytics_events 
            WHERE project_id = :projectId 
            GROUP BY client_ip 
            ORDER BY total DESC 
            LIMIT :limit
            """;

        Query query = entityManager.createNativeQuery(sql);
        query.setParameter("projectId", projectId);
        query.setParameter("limit", limit);

        List<Object[]> results = query.getResultList();
        List<TopClientResponse> topClients = new ArrayList<>();

        int rank = 1;
        for (Object[] row : results) {
            String ip = (String) row[0];
            long total = ((Number) row[1]).longValue();
            long throttled = ((Number) row[2]).longValue();
            double rate = total > 0 ? ((double) throttled / total) * 100 : 0;

            topClients.add(TopClientResponse.builder()
                    .rank(rank++)
                    .clientIp(ip)
                    .totalRequests(total)
                    .throttledCount(throttled)
                    .throttleRate(rate)
                    .build());
        }

        return topClients;
    }

    public void ingestEvent(AnalyticsEvent event) {
        analyticsEventRepository.save(event);
        
        // Async evaluate alerts (In a real app, publish to a queue instead)
        // Spring @Async on alertService would work well here.
        alertService.evaluateAlerts(event.getProject().getId());
    }

    public List<RecentAlertResponse> getRecentAlerts(UUID projectId, int limit) {
        List<RecentAlertResponse> alerts = analyticsEventRepository.findRecentAlerts(projectId, PageRequest.of(0, limit));
        LocalDateTime now = LocalDateTime.now();
        
        for (RecentAlertResponse alert : alerts) {
            long minutes = java.time.Duration.between(alert.getTimestamp(), now).toMinutes();
            if (minutes == 0) {
                alert.setTime("Just now");
            } else if (minutes < 60) {
                alert.setTime(minutes + " min ago");
            } else {
                long hours = minutes / 60;
                alert.setTime(hours + "h ago");
            }
        }
        
        return alerts;
    }
}
