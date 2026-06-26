package com.nit.APIRateLimiter.scheduler;

import com.nit.APIRateLimiter.service.WebhookService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

@Slf4j
@Configuration
@EnableScheduling
public class WebhookRetryScheduler {

    private final WebhookService webhookService;

    public WebhookRetryScheduler(WebhookService webhookService) {
        this.webhookService = webhookService;
    }

    @Scheduled(fixedDelay = 60000)
    public void retryFailedWebhooks() {
        try {
            webhookService.retryAllFailed();
        } catch (Exception e) {
            log.error("Error during webhook retry schedule: ", e);
        }
    }
}
