package com.nit.APIRateLimiter.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RecentAlertResponse {
    private String id;
    private String endpoint;
    private String ip;
    private Long count;
    private String time;
    private String severity;
    private LocalDateTime timestamp;

    public RecentAlertResponse(String endpoint, String ip, Long count, LocalDateTime timestamp) {
        this.endpoint = endpoint;
        this.ip = ip != null ? ip : "Unknown";
        this.count = count;
        this.timestamp = timestamp;
        this.id = endpoint + "-" + this.ip;
        
        if (count > 50) {
            this.severity = "high";
        } else if (count > 20) {
            this.severity = "medium";
        } else {
            this.severity = "low";
        }
        
        // time string will be populated in service or frontend
    }
}
