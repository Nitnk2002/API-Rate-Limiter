package com.nit.APIRateLimiter.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
public class AnalyticsQueryRequest {
    @NotNull(message = "Project ID is required")
    private UUID projectId;

    @NotNull(message = "From timestamp is required")
    private LocalDateTime from;

    @NotNull(message = "To timestamp is required")
    private LocalDateTime to;

    @NotNull(message = "Interval is required")
    private String interval; // HOUR, DAY, WEEK
}
