package com.nit.APIRateLimiter.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nit.APIRateLimiter.entity.Alert;
import com.nit.APIRateLimiter.entity.WebhookDelivery;
import com.nit.APIRateLimiter.enums.DeliveryStatus;
import com.nit.APIRateLimiter.repository.WebhookDeliveryRepository;
import com.nit.APIRateLimiter.util.HmacValidator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
public class WebhookService {

    private final WebhookDeliveryRepository deliveryRepository;
    private final HmacValidator hmacValidator;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    private static final int MAX_ATTEMPTS = 5;

    public WebhookService(WebhookDeliveryRepository deliveryRepository, HmacValidator hmacValidator, ObjectMapper objectMapper) {
        this.deliveryRepository = deliveryRepository;
        this.hmacValidator = hmacValidator;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    @Transactional
    public void deliver(Alert alert, Map<String, Object> payloadData) {
        try {
            String payloadJson = objectMapper.writeValueAsString(payloadData);
            
            WebhookDelivery delivery = WebhookDelivery.builder()
                    .alert(alert)
                    .url(alert.getWebhookUrl())
                    .payload(payloadJson)
                    .status(DeliveryStatus.PENDING)
                    .attempts(0)
                    .build();
                    
            delivery = deliveryRepository.save(delivery);
            executeDelivery(delivery);
            
        } catch (Exception e) {
            log.error("Failed to prepare webhook delivery for alert {}", alert.getId(), e);
        }
    }

    public void executeDelivery(WebhookDelivery delivery) {
        delivery.setAttempts(delivery.getAttempts() + 1);
        
        try {
            String signature = hmacValidator.signPayload(delivery.getPayload());
            
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(delivery.getUrl()))
                    .header("Content-Type", "application/json")
                    .header("X-Signature", "hmac-sha256=" + signature)
                    .POST(HttpRequest.BodyPublishers.ofString(delivery.getPayload()))
                    .timeout(Duration.ofSeconds(10))
                    .build();
                    
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            
            delivery.setResponseStatus(response.statusCode());
            delivery.setResponseBody(response.body().substring(0, Math.min(response.body().length(), 1000)));
            
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                delivery.setStatus(DeliveryStatus.SUCCESS);
                delivery.setNextRetryAt(null);
            } else {
                handleFailure(delivery);
            }
            
        } catch (Exception e) {
            delivery.setResponseBody(e.getMessage());
            handleFailure(delivery);
        }
        
        deliveryRepository.save(delivery);
    }

    private void handleFailure(WebhookDelivery delivery) {
        if (delivery.getAttempts() >= MAX_ATTEMPTS) {
            delivery.setStatus(DeliveryStatus.DEAD);
            delivery.setNextRetryAt(null);
        } else {
            delivery.setStatus(DeliveryStatus.FAILED);
            // Exponential backoff: 2 mins, 4 mins, 8 mins, 16 mins
            int delayMinutes = (int) Math.pow(2, delivery.getAttempts());
            delivery.setNextRetryAt(LocalDateTime.now().plusMinutes(delayMinutes));
        }
    }

    @Transactional
    public void retry(UUID deliveryId) {
        WebhookDelivery delivery = deliveryRepository.findById(deliveryId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery not found"));
                
        if (delivery.getStatus() == DeliveryStatus.SUCCESS) {
            return;
        }
        
        executeDelivery(delivery);
    }

    @Transactional
    public void retryAllFailed() {
        List<WebhookDelivery> failedDeliveries = deliveryRepository
                .findByStatusAndNextRetryAtBefore(DeliveryStatus.FAILED, LocalDateTime.now());
                
        if (!failedDeliveries.isEmpty()) {
            log.info("Retrying {} failed webhooks", failedDeliveries.size());
            for (WebhookDelivery delivery : failedDeliveries) {
                executeDelivery(delivery);
            }
        }
    }
}
