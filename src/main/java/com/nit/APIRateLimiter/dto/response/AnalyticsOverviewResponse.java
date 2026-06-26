package com.nit.APIRateLimiter.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnalyticsOverviewResponse {
    private long totalRequests;
    private long throttledCount;
    private double throttleRate; // percentage 0.0 to 100.0
    private long activeKeys;
    private long activeRules;
    private long peakRps;
    private double deltaVsYesterday; // percentage change
}
