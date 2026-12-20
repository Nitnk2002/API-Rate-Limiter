package com.nit.APIRateLimiter.config;

import com.nit.APIRateLimiter.entity.AnalyticsEvent;
import com.nit.APIRateLimiter.entity.ApiKey;
import com.nit.APIRateLimiter.repository.ApiKeyRepository;
import com.nit.APIRateLimiter.service.AnalyticsService;
import com.nit.APIRateLimiter.service.RateLimiterService;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    private final RateLimiterService rateLimiterService;
    private final ApiKeyRepository apiKeyRepository;
    private final PasswordEncoder passwordEncoder;
    private final AnalyticsService analyticsService;

    public RateLimitInterceptor(RateLimiterService rateLimiterService,
                                ApiKeyRepository apiKeyRepository,
                                PasswordEncoder passwordEncoder,
                                AnalyticsService analyticsService) {
        this.rateLimiterService = rateLimiterService;
        this.apiKeyRepository = apiKeyRepository;
        this.passwordEncoder = passwordEncoder;
        this.analyticsService = analyticsService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String rawKey = request.getHeader("X-API-KEY");
        if (rawKey == null || rawKey.isEmpty()) {
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            response.getWriter().write("{\"error\": \"Missing X-API-KEY header\"}");
            return false;
        }

        // Extract prefix to look up in DB
        if (!rawKey.startsWith("rl_") || rawKey.length() < 10) {
            response.setStatus(HttpStatus.UNAUTHORIZED.value());
            response.getWriter().write("{\"error\": \"Invalid API Key format\"}");
            return false;
        }

        String prefix = rawKey.substring(0, 10);
        Optional<ApiKey> apiKeyOpt = apiKeyRepository.findByKeyPrefix(prefix);
        
        if (apiKeyOpt.isEmpty() || !passwordEncoder.matches(rawKey, apiKeyOpt.get().getKeyHash()) || !apiKeyOpt.get().getIsActive()) {
            response.setStatus(HttpStatus.UNAUTHORIZED.value());
            response.getWriter().write("{\"error\": \"Invalid or revoked API Key\"}");
            return false;
        }

        ApiKey apiKey = apiKeyOpt.get();

        try {
            Bucket bucket = rateLimiterService.resolveBucket(apiKey, request.getRequestURI(), request.getRemoteAddr());
            ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
            boolean isConsumed = probe.isConsumed();

            // Log analytics event
            AnalyticsEvent event = AnalyticsEvent.builder()
                .project(apiKey.getProject())
                .user(apiKey.getUser()) // Required by database schema
                .apiKey(apiKey)
                .endpoint(request.getRequestURI())
                .method(request.getMethod()) // Required by database schema
                .clientIp(request.getRemoteAddr())
                .userAgent(request.getHeader("User-Agent"))
                .statusCode(isConsumed ? 200 : 429)
                .isThrottled(!isConsumed)
                .responseTimeMs(5L) // Mock latency
                .build();
            analyticsService.ingestEvent(event);

            if (isConsumed) {
                response.addHeader("X-Rate-Limit-Remaining", String.valueOf(probe.getRemainingTokens()));
                return true;
            } else {
                long waitForRefillSeconds = TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill());
                response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                response.setContentType("application/json");
                response.addHeader("X-Rate-Limit-Retry-After-Seconds", String.valueOf(waitForRefillSeconds));
                response.getWriter().write(String.format(
                        "{\"error\": \"Too Many Requests\", \"message\": \"Rate limit exceeded. Please try again in %d seconds.\"}",
                        waitForRefillSeconds
                ));
                return false;
            }
        } catch (Exception e) {
            System.err.println("Rate Limiter Error: " + e.getMessage());
            return true;
        }
    }
}