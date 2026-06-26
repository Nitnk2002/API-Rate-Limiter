package com.nit.APIRateLimiter.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.UUID;

@Data
public class CreateApiKeyRequest {
    @NotBlank(message = "API Key name is required")
    private String name;

    private Integer rateLimitOverride;
}
