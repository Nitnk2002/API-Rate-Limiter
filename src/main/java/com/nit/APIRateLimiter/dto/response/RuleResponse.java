package com.nit.APIRateLimiter.dto.response;

import com.nit.APIRateLimiter.enums.RuleAlgorithm;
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
public class RuleResponse {
    private UUID id;
    private String name;
    private String keyPattern;
    private Integer limitPerWindow;
    private Integer windowSeconds;
    private RuleAlgorithm algorithm;
    private Boolean isActive;
    private LocalDateTime createdAt;
}
