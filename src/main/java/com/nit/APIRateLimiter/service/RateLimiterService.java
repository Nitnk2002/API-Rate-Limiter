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

    public Bucket resolveBucket(ApiKey apiKey, String endpoint, String ip) {
        List<RateLimitRule> rules = ruleRepository.findByProjectId(apiKey.getProject().getId());
        
        RateLimitRule matchedRule = null;
        if (rules != null && !rules.isEmpty()) {
            // First, try to find a rule that matches the endpoint pattern
            matchedRule = rules.stream()
                .filter(RateLimitRule::getIsActive)
                .filter(r -> r.getKeyPattern() != null && !r.getKeyPattern().trim().isEmpty())
                .filter(r -> {
                    try {
                        return endpoint != null && java.util.regex.Pattern.compile(r.getKeyPattern()).matcher(endpoint).find();
                    } catch (Exception e) {
                        return false;
                    }
                })
                .findFirst()
                .orElse(null);
                
            // If no specific pattern matched, try to find a global rule (empty pattern)
            if (matchedRule == null) {
                matchedRule = rules.stream()
                    .filter(RateLimitRule::getIsActive)
                    .filter(r -> r.getKeyPattern() == null || r.getKeyPattern().trim().isEmpty())
                    .findFirst()
                    .orElse(null);
            }
        }

        // Construct a unique bucket key based on the API Key AND the matched rule
        String ruleIdentifier = matchedRule != null ? matchedRule.getId().toString() : "global";
        String bucketKeyString = apiKey.getId().toString() + ":" + ruleIdentifier;
        byte[] keyBytes = bucketKeyString.getBytes();

        final RateLimitRule finalMatchedRule = matchedRule;
        return proxyManager.builder().build(keyBytes, () -> getConfigForApiKey(apiKey, finalMatchedRule));
    }

    private BucketConfiguration getConfigForApiKey(ApiKey apiKey, RateLimitRule rule) {
        // 1. Check for API-key specific override
        if (apiKey.getRateLimitOverride() != null) {
            return buildConfig(apiKey.getRateLimitOverride(), 60); // Overrides are assumed to be per minute
        }

        // 2. Use the matched rule
        if (rule != null) {
            return buildConfig(rule.getLimitPerWindow(), rule.getWindowSeconds());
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
