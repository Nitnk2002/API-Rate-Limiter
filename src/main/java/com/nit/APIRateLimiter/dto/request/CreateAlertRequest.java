package com.nit.APIRateLimiter.dto.request;

import com.nit.APIRateLimiter.enums.AlertType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

@Data
public class CreateAlertRequest {
    @NotNull(message = "Project ID is required")
    private UUID projectId;

    @NotNull(message = "Alert type is required")
    private AlertType type;

    @NotNull(message = "Threshold is required")
    @Min(value = 1, message = "Threshold must be between 1 and 100")
    @Max(value = 100, message = "Threshold must be between 1 and 100")
    private Integer threshold;

    private String webhookUrl;
    
    private Boolean emailEnabled = true;
}
