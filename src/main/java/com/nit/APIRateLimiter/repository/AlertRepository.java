package com.nit.APIRateLimiter.repository;

import com.nit.APIRateLimiter.entity.Alert;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AlertRepository extends JpaRepository<Alert, UUID> {
    List<Alert> findByUserId(UUID userId);
    List<Alert> findByProjectIdAndIsActiveTrue(UUID projectId);
    Optional<Alert> findByIdAndUserId(UUID id, UUID userId);
}
