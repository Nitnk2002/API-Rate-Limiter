package com.nit.APIRateLimiter.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SdkCheckRequest {
    
    @NotBlank(message = "IP address is required")
    private String ip;
    
    @NotBlank(message = "Endpoint path is required")
    private String endpoint;
    
    private String method = "GET";
    
    private String userAgent = "Unknown SDK";
}
