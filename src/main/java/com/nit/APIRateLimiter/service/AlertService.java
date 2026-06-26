package com.nit.APIRateLimiter.service;

import com.nit.APIRateLimiter.dto.request.CreateAlertRequest;
import com.nit.APIRateLimiter.dto.response.AlertResponse;
import com.nit.APIRateLimiter.entity.Alert;
import com.nit.APIRateLimiter.entity.Project;
import com.nit.APIRateLimiter.entity.User;
import com.nit.APIRateLimiter.enums.AlertType;
import com.nit.APIRateLimiter.enums.Plan;
import com.nit.APIRateLimiter.exception.PlanLimitExceededException;
import com.nit.APIRateLimiter.exception.ResourceNotFoundException;
import com.nit.APIRateLimiter.exception.UnauthorizedException;
import com.nit.APIRateLimiter.exception.ValidationException;
import com.nit.APIRateLimiter.repository.AlertRepository;
import com.nit.APIRateLimiter.repository.AnalyticsEventRepository;
import com.nit.APIRateLimiter.repository.ProjectRepository;
import com.nit.APIRateLimiter.repository.UserRepository;
import com.nit.APIRateLimiter.util.PlanLimits;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
public class AlertService {

    private final AlertRepository alertRepository;
    private final ProjectRepository projectRepository;
    private final AnalyticsEventRepository analyticsEventRepository;
    private final UserRepository userRepository;
    private final EmailService emailService;
    private final WebhookService webhookService;

    public AlertService(AlertRepository alertRepository, ProjectRepository projectRepository, 
                        AnalyticsEventRepository analyticsEventRepository, UserRepository userRepository,
                        EmailService emailService, WebhookService webhookService) {
        this.alertRepository = alertRepository;
        this.projectRepository = projectRepository;
        this.analyticsEventRepository = analyticsEventRepository;
        this.userRepository = userRepository;
        this.emailService = emailService;
        this.webhookService = webhookService;
    }

    public List<AlertResponse> listAlerts(UUID userId) {
        return alertRepository.findByUserId(userId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public AlertResponse createAlert(UUID userId, CreateAlertRequest request) {
        Project project = projectRepository.findByIdAndUserIdAndIsDeletedFalse(request.getProjectId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
                
        User user = userRepository.findById(userId).orElseThrow();

        if (request.getWebhookUrl() != null && !request.getWebhookUrl().isEmpty()) {
            if (!PlanLimits.webhooksEnabled(user.getPlan())) {
                throw new PlanLimitExceededException("Webhooks require PRO or ENTERPRISE plan");
            }
        }

        Alert alert = Alert.builder()
                .user(user)
                .project(project)
                .type(request.getType())
                .threshold(request.getThreshold())
                .webhookUrl(request.getWebhookUrl())
                .emailEnabled(request.getEmailEnabled())
                .build();
                
        alert = alertRepository.save(alert);
        return mapToResponse(alert);
    }

    @Transactional
    public AlertResponse updateAlert(UUID userId, UUID alertId, CreateAlertRequest request) {
        Alert alert = alertRepository.findByIdAndUserId(alertId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Alert not found"));
                
        if (request.getWebhookUrl() != null && !request.getWebhookUrl().isEmpty()) {
            if (!PlanLimits.webhooksEnabled(alert.getUser().getPlan())) {
                throw new PlanLimitExceededException("Webhooks require PRO or ENTERPRISE plan");
            }
        }

        alert.setType(request.getType());
        alert.setThreshold(request.getThreshold());
        alert.setWebhookUrl(request.getWebhookUrl());
        alert.setEmailEnabled(request.getEmailEnabled());
        
        alert = alertRepository.save(alert);
        return mapToResponse(alert);
    }

    @Transactional
    public void deleteAlert(UUID userId, UUID alertId) {
        Alert alert = alertRepository.findByIdAndUserId(alertId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Alert not found"));
        alertRepository.delete(alert);
    }

    @Transactional
    public void evaluateAlerts(UUID projectId) {
        Project project = projectRepository.findById(projectId).orElse(null);
        if (project == null) return;
        
        List<Alert> activeAlerts = alertRepository.findByProjectIdAndIsActiveTrue(projectId);
        if (activeAlerts.isEmpty()) return;

        User user = project.getUser();
        long maxRequests = PlanLimits.maxRequestsPerMonth(user.getPlan());
        
        LocalDateTime startOfMonth = LocalDateTime.now().withDayOfMonth(1).truncatedTo(ChronoUnit.DAYS);
        long currentUsage = analyticsEventRepository.countByUserIdAndTimestampAfter(user.getId(), startOfMonth);
        
        double currentPercent = ((double) currentUsage / maxRequests) * 100;

        for (Alert alert : activeAlerts) {
            if (shouldTrigger(alert, currentPercent)) {
                triggerAlert(alert, (int) currentPercent);
            }
        }
    }

    private boolean shouldTrigger(Alert alert, double currentPercent) {
        if (currentPercent < alert.getThreshold()) {
            return false;
        }
        
        if (alert.getLastTriggeredAt() != null && 
            alert.getLastTriggeredAt().isAfter(LocalDateTime.now().minusHours(24))) {
            return false; // Don't trigger same alert more than once a day
        }
        
        return true;
    }

    private void triggerAlert(Alert alert, int percent) {
        if (alert.getEmailEnabled()) {
            emailService.sendQuotaWarning(alert.getUser(), alert.getProject(), percent);
        }
        
        if (alert.getWebhookUrl() != null && !alert.getWebhookUrl().isEmpty()) {
            Map<String, Object> payload = Map.of(
                "alertId", alert.getId(),
                "projectId", alert.getProject().getId(),
                "type", alert.getType(),
                "threshold", alert.getThreshold(),
                "currentPercent", percent,
                "timestamp", LocalDateTime.now()
            );
            webhookService.deliver(alert, payload);
        }
        
        alert.setLastTriggeredAt(LocalDateTime.now());
        alertRepository.save(alert);
    }

    public void testWebhook(UUID userId, UUID alertId) {
        Alert alert = alertRepository.findByIdAndUserId(alertId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Alert not found"));
                
        if (!PlanLimits.webhooksEnabled(alert.getUser().getPlan())) {
            throw new PlanLimitExceededException("Webhooks require PRO plan");
        }
        
        if (alert.getWebhookUrl() == null || alert.getWebhookUrl().isEmpty()) {
            throw new ValidationException("Alert has no webhook URL configured", Map.of());
        }

        Map<String, Object> payload = Map.of(
            "test", true,
            "alertId", alert.getId(),
            "projectId", alert.getProject().getId(),
            "message", "This is a test webhook delivery from API Rate Limiter."
        );
        webhookService.deliver(alert, payload);
    }

    private AlertResponse mapToResponse(Alert alert) {
        return AlertResponse.builder()
                .id(alert.getId())
                .projectId(alert.getProject().getId())
                .type(alert.getType())
                .threshold(alert.getThreshold())
                .isActive(alert.getIsActive())
                .lastTriggeredAt(alert.getLastTriggeredAt())
                .webhookUrl(alert.getWebhookUrl())
                .emailEnabled(alert.getEmailEnabled())
                .createdAt(alert.getCreatedAt())
                .build();
    }
}
