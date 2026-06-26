package com.nit.APIRateLimiter.repository;

import com.nit.APIRateLimiter.entity.RateLimitRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface RateLimitRuleRepository extends JpaRepository<RateLimitRule, UUID> {
    List<RateLimitRule> findByProjectId(UUID projectId);
    Optional<RateLimitRule> findByIdAndProjectId(UUID id, UUID projectId);
    long countByProjectId(UUID projectId);
}
