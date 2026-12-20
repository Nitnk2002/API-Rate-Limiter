package com.nit.APIRateLimiter.service;

import com.nit.APIRateLimiter.entity.ApiKey;
import com.nit.APIRateLimiter.entity.Project;
import com.nit.APIRateLimiter.entity.RateLimitRule;
import com.nit.APIRateLimiter.repository.RateLimitRuleRepository;
import io.github.bucket4j.Bucket;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
public class RateLimiterServiceIntegrationTest {

    @Autowired
    private RateLimiterService rateLimiterService;

    @MockBean
    private RateLimitRuleRepository ruleRepository;

    @Test
    public void testEndpointIsolation() {
        // Mock data
        Project project = new Project();
        project.setId(UUID.randomUUID());

        ApiKey apiKey = new ApiKey();
        apiKey.setId(UUID.randomUUID());
        apiKey.setProject(project);

        RateLimitRule usersRule = new RateLimitRule();
        usersRule.setId(UUID.randomUUID());
        usersRule.setKeyPattern("^/api/users.*");
        usersRule.setLimitPerWindow(2);
        usersRule.setWindowSeconds(60);
        usersRule.setIsActive(true);

        RateLimitRule dataRule = new RateLimitRule();
        dataRule.setId(UUID.randomUUID());
        dataRule.setKeyPattern("^/api/data.*");
        dataRule.setLimitPerWindow(2);
        dataRule.setWindowSeconds(60);
        dataRule.setIsActive(true);

        Mockito.when(ruleRepository.findByProjectId(project.getId())).thenReturn(List.of(usersRule, dataRule));

        // Test Endpoint A (/api/users)
        Bucket usersBucket = rateLimiterService.resolveBucket(apiKey, "/api/users", "127.0.0.1");
        assertTrue(usersBucket.tryConsume(1), "First request to users should succeed");
        assertTrue(usersBucket.tryConsume(1), "Second request to users should succeed");
        assertFalse(usersBucket.tryConsume(1), "Third request to users should be blocked");

        // Test Endpoint B (/api/data) - SHOULD BE ISOLATED!
        Bucket dataBucket = rateLimiterService.resolveBucket(apiKey, "/api/data", "127.0.0.1");
        assertTrue(dataBucket.tryConsume(1), "First request to data should succeed because it's a separate bucket!");
        assertTrue(dataBucket.tryConsume(1), "Second request to data should succeed");
        assertFalse(dataBucket.tryConsume(1), "Third request to data should be blocked");
        
        System.out.println("TEST PASSED: Endpoints are perfectly isolated into different buckets!");
    }
}
