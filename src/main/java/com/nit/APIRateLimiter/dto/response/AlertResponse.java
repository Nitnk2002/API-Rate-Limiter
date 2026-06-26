package com.nit.APIRateLimiter.dto.response;

import com.nit.APIRateLimiter.enums.AlertType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AlertResponse {
    private UUID id;
    private UUID projectId;
    private AlertType type;
    private Integer threshold;
    private Boolean isActive;
    private LocalDateTime lastTriggeredAt;
    private String webhookUrl;
    private Boolean emailEnabled;
    private LocalDateTime createdAt;
}
