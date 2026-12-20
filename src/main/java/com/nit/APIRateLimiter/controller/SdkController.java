package com.nit.APIRateLimiter.controller;

import com.nit.APIRateLimiter.dto.request.SdkCheckRequest;
import com.nit.APIRateLimiter.entity.AnalyticsEvent;
import com.nit.APIRateLimiter.entity.ApiKey;
import com.nit.APIRateLimiter.repository.ApiKeyRepository;
import com.nit.APIRateLimiter.service.AnalyticsService;
import com.nit.APIRateLimiter.service.RateLimiterService;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/v1/sdk")
public class SdkController {

    private final RateLimiterService rateLimiterService;
    private final ApiKeyRepository apiKeyRepository;
    private final PasswordEncoder passwordEncoder;
    private final AnalyticsService analyticsService;

    public SdkController(RateLimiterService rateLimiterService,
                         ApiKeyRepository apiKeyRepository,
                         PasswordEncoder passwordEncoder,
                         AnalyticsService analyticsService) {
        this.rateLimiterService = rateLimiterService;
        this.apiKeyRepository = apiKeyRepository;
        this.passwordEncoder = passwordEncoder;
        this.analyticsService = analyticsService;
    }

    @PostMapping("/check")
    public ResponseEntity<?> checkLimit(
            @RequestHeader("X-API-KEY") String rawKey,
            @Valid @RequestBody SdkCheckRequest request) {

        if (rawKey == null || rawKey.isEmpty() || !rawKey.startsWith("rl_") || rawKey.length() < 10) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid API Key format"));
        }

        String prefix = rawKey.substring(0, 10);
        Optional<ApiKey> apiKeyOpt = apiKeyRepository.findByKeyPrefix(prefix);

        if (apiKeyOpt.isEmpty() || !passwordEncoder.matches(rawKey, apiKeyOpt.get().getKeyHash()) || !apiKeyOpt.get().getIsActive()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid or revoked API Key"));
        }

        ApiKey apiKey = apiKeyOpt.get();
        long startTime = System.currentTimeMillis();

        try {
            Bucket bucket = rateLimiterService.resolveBucket(apiKey, request.getEndpoint(), request.getIp());
            ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
            boolean isConsumed = probe.isConsumed();
            
            long latency = System.currentTimeMillis() - startTime;

            AnalyticsEvent event = AnalyticsEvent.builder()
                .project(apiKey.getProject())
                .user(apiKey.getUser())
                .apiKey(apiKey)
                .endpoint(request.getEndpoint())
                .method(request.getMethod())
                .clientIp(request.getIp())
                .userAgent(request.getUserAgent())
                .statusCode(isConsumed ? 200 : 429)
                .isThrottled(!isConsumed)
                .responseTimeMs(latency)
                .build();
            analyticsService.ingestEvent(event);

            if (isConsumed) {
                return ResponseEntity.ok()
                        .header("X-Rate-Limit-Remaining", String.valueOf(probe.getRemainingTokens()))
                        .body(Map.of(
                                "success", true,
                                "allowed", true,
                                "remainingTokens", probe.getRemainingTokens()
                        ));
            } else {
                long waitForRefillSeconds = TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill());
                return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                        .header("X-Rate-Limit-Retry-After-Seconds", String.valueOf(waitForRefillSeconds))
                        .body(Map.of(
                                "success", false,
                                "allowed", false,
                                "retryAfterSeconds", waitForRefillSeconds,
                                "message", "Rate limit exceeded"
                        ));
            }
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Internal server error"));
        }
    }
}
