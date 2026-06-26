package com.nit.APIRateLimiter.repository;

import com.nit.APIRateLimiter.entity.WebhookDelivery;
import com.nit.APIRateLimiter.enums.DeliveryStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface WebhookDeliveryRepository extends JpaRepository<WebhookDelivery, UUID> {
    List<WebhookDelivery> findByAlertId(UUID alertId);
    List<WebhookDelivery> findByStatusAndNextRetryAtBefore(DeliveryStatus status, LocalDateTime now);
}
