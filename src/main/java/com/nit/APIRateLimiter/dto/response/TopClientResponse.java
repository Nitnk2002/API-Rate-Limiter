package com.nit.APIRateLimiter.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TopClientResponse {
    private int rank;
    private String clientIp;
    private long totalRequests;
    private long throttledCount;
    private double throttleRate;
}
