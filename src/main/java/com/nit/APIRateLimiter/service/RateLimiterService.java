package com.nit.APIRateLimiter.service;

import com.nit.APIRateLimiter.entity.ApiKey;
import com.nit.APIRateLimiter.entity.RateLimitRule;
import com.nit.APIRateLimiter.repository.RateLimitRuleRepository;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.Refill;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;

@Service
public class RateLimiterService {

    private final ProxyManager<byte[]> proxyManager;
    private final RateLimitRuleRepository ruleRepository;

    public RateLimiterService(ProxyManager<byte[]> proxyManager, RateLimitRuleRepository ruleRepository) {
        this.proxyManager = proxyManager;
        this.ruleRepository = ruleRepository;
    }

    public Bucket resolveBucket(ApiKey apiKey) {
        // Use the API key UUID as the bucket key to group all requests from this key
        byte[] keyBytes = apiKey.getId().toString().getBytes();

        return proxyManager.builder().build(keyBytes, () -> getConfigForApiKey(apiKey));
    }

    private BucketConfiguration getConfigForApiKey(ApiKey apiKey) {
        // 1. Check for API-key specific override
        if (apiKey.getRateLimitOverride() != null) {
            return buildConfig(apiKey.getRateLimitOverride(), 60); // Overrides are assumed to be per minute
        }

        // 2. Fetch project rules
        List<RateLimitRule> rules = ruleRepository.findByProjectId(apiKey.getProject().getId());
        if (rules != null && !rules.isEmpty()) {
            // Pick the first active rule
            RateLimitRule rule = rules.stream().filter(RateLimitRule::getIsActive).findFirst().orElse(null);
            if (rule != null) {
                return buildConfig(rule.getLimitPerWindow(), rule.getWindowSeconds());
            }
        }

        // 3. Fallback default
        return buildConfig(5, 60);
    }

    private BucketConfiguration buildConfig(int limit, int windowSeconds) {
        return BucketConfiguration.builder()
                .addLimit(Bandwidth.classic(limit, Refill.intervally(limit, Duration.ofSeconds(windowSeconds))))
                .build();
    }
}
