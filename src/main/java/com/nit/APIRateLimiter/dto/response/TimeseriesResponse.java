package com.nit.APIRateLimiter.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TimeseriesResponse {
    private LocalDateTime timestamp;
    private long requests;
    private long throttled;
}
