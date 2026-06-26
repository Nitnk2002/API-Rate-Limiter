package com.nit.APIRateLimiter.repository;

import com.nit.APIRateLimiter.entity.ApiKey;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ApiKeyRepository extends JpaRepository<ApiKey, UUID> {
    List<ApiKey> findByUserId(UUID userId);
    Optional<ApiKey> findByIdAndUserId(UUID id, UUID userId);
    Optional<ApiKey> findByKeyHash(String keyHash);
    Optional<ApiKey> findByKeyPrefix(String keyPrefix);
    long countByUserIdAndIsActiveTrue(UUID userId);
}
