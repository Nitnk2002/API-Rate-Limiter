package com.nit.APIRateLimiter.scheduler;

import com.nit.APIRateLimiter.entity.User;
import com.nit.APIRateLimiter.repository.AnalyticsEventRepository;
import com.nit.APIRateLimiter.repository.UserRepository;
import com.nit.APIRateLimiter.util.PlanLimits;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
public class AnalyticsCleanupScheduler {

    private final UserRepository userRepository;
    private final AnalyticsEventRepository analyticsEventRepository;

    public AnalyticsCleanupScheduler(UserRepository userRepository, AnalyticsEventRepository analyticsEventRepository) {
        this.userRepository = userRepository;
        this.analyticsEventRepository = analyticsEventRepository;
    }

    @Scheduled(cron = "0 0 2 * * *") // 2 AM daily
    @Transactional
    public void cleanupOldAnalytics() {
        log.info("Starting daily analytics cleanup...");
        List<User> users = userRepository.findAll();
        
        for (User user : users) {
            int retentionDays = PlanLimits.analyticsRetentionDays(user.getPlan());
            LocalDateTime cutoffDate = LocalDateTime.now().minusDays(retentionDays);
            
            try {
                analyticsEventRepository.deleteOlderThanForUser(user.getId(), cutoffDate);
            } catch (Exception e) {
                log.error("Failed to cleanup analytics for user {}", user.getId(), e);
            }
        }
        log.info("Finished daily analytics cleanup.");
    }
}
