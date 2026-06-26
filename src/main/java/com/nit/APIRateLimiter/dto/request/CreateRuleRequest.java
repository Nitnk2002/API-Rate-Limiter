package com.nit.APIRateLimiter.dto.request;

import com.nit.APIRateLimiter.enums.RuleAlgorithm;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CreateRuleRequest {
    @NotBlank(message = "Rule name is required")
    private String name;

    private String keyPattern;

    @NotNull(message = "Limit per window is required")
    @Min(value = 1, message = "Limit must be at least 1")
    private Integer limitPerWindow;

    @NotNull(message = "Window seconds is required")
    @Min(value = 1, message = "Window must be at least 1 second")
    private Integer windowSeconds;

    @NotNull(message = "Algorithm is required")
    private RuleAlgorithm algorithm;
}
