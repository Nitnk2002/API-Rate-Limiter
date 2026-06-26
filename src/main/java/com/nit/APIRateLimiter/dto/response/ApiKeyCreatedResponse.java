package com.nit.APIRateLimiter.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiKeyCreatedResponse {
    private ApiKeyResponse apiKey;
    private String plaintextKey; // returned ONCE
}
