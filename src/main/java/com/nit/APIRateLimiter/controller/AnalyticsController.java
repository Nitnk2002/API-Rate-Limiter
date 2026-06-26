package com.nit.APIRateLimiter.controller;

import com.nit.APIRateLimiter.dto.response.AnalyticsOverviewResponse;
import com.nit.APIRateLimiter.dto.response.TimeseriesResponse;
import com.nit.APIRateLimiter.dto.response.TopClientResponse;
import com.nit.APIRateLimiter.dto.response.RecentAlertResponse;
import com.nit.APIRateLimiter.security.JwtTokenProvider;
import com.nit.APIRateLimiter.service.AnalyticsService;
import com.nit.APIRateLimiter.util.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/analytics")
@Tag(name = "Analytics", description = "Endpoints for viewing traffic and rate limit analytics")
@SecurityRequirement(name = "bearerAuth")
public class AnalyticsController {

    private final AnalyticsService analyticsService;
    private final JwtTokenProvider tokenProvider;

    public AnalyticsController(AnalyticsService analyticsService, JwtTokenProvider tokenProvider) {
        this.analyticsService = analyticsService;
        this.tokenProvider = tokenProvider;
    }

    @GetMapping("/overview")
    @Operation(summary = "Get high-level analytics overview")
    public ResponseEntity<ApiResponse<AnalyticsOverviewResponse>> getOverview(
            HttpServletRequest request,
            @RequestParam(required = false) UUID projectId,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to) {
        UUID userId = extractUserId(request);
        
        LocalDateTime fromTime = null;
        LocalDateTime toTime = null;
        if (StringUtils.hasText(from)) {
            fromTime = java.time.Instant.parse(from).atZone(java.time.ZoneId.systemDefault()).toLocalDateTime();
        }
        if (StringUtils.hasText(to)) {
            toTime = java.time.Instant.parse(to).atZone(java.time.ZoneId.systemDefault()).toLocalDateTime();
        }
        
        return ResponseEntity.ok(ApiResponse.success(analyticsService.getOverview(userId, projectId, fromTime, toTime)));
    }

    @GetMapping("/timeseries")
    @Operation(summary = "Get timeseries data for charts")
    public ResponseEntity<ApiResponse<List<TimeseriesResponse>>> getTimeseries(
            HttpServletRequest request,
            @RequestParam UUID projectId,
            @RequestParam String from,
            @RequestParam String to,
            @RequestParam(defaultValue = "HOUR") String interval) {
            
        LocalDateTime fromTime = java.time.Instant.parse(from).atZone(java.time.ZoneId.systemDefault()).toLocalDateTime();
        LocalDateTime toTime = java.time.Instant.parse(to).atZone(java.time.ZoneId.systemDefault()).toLocalDateTime();
        
        return ResponseEntity.ok(ApiResponse.success(analyticsService.getTimeseries(projectId, fromTime, toTime, interval)));
    }

    @GetMapping("/top-clients")
    @Operation(summary = "Get top clients by request volume")
    public ResponseEntity<ApiResponse<List<TopClientResponse>>> getTopClients(
            HttpServletRequest request,
            @RequestParam UUID projectId,
            @RequestParam(defaultValue = "10") int limit) {
        return ResponseEntity.ok(ApiResponse.success(analyticsService.getTopClients(projectId, limit)));
    }

    @GetMapping("/recent-alerts")
    @Operation(summary = "Get recent rate limit violations")
    public ResponseEntity<ApiResponse<List<RecentAlertResponse>>> getRecentAlerts(
            HttpServletRequest request,
            @RequestParam UUID projectId,
            @RequestParam(defaultValue = "10") int limit) {
        return ResponseEntity.ok(ApiResponse.success(analyticsService.getRecentAlerts(projectId, limit)));
    }

    private UUID extractUserId(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            String jwt = bearerToken.substring(7);
            return tokenProvider.extractUserId(jwt);
        }
        throw new RuntimeException("User ID could not be extracted from token");
    }
}
