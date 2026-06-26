package com.nit.APIRateLimiter.controller;

import com.nit.APIRateLimiter.dto.request.CreateAlertRequest;
import com.nit.APIRateLimiter.dto.response.AlertResponse;
import com.nit.APIRateLimiter.security.JwtTokenProvider;
import com.nit.APIRateLimiter.service.AlertService;
import com.nit.APIRateLimiter.util.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/alerts")
@Tag(name = "Alerts", description = "Endpoints for managing usage alerts and webhooks")
@SecurityRequirement(name = "bearerAuth")
public class AlertController {

    private final AlertService alertService;
    private final JwtTokenProvider tokenProvider;

    public AlertController(AlertService alertService, JwtTokenProvider tokenProvider) {
        this.alertService = alertService;
        this.tokenProvider = tokenProvider;
    }

    @GetMapping
    @Operation(summary = "List all alerts for user")
    public ResponseEntity<ApiResponse<List<AlertResponse>>> listAlerts(HttpServletRequest request) {
        UUID userId = extractUserId(request);
        return ResponseEntity.ok(ApiResponse.success(alertService.listAlerts(userId)));
    }

    @PostMapping
    @Operation(summary = "Create a new alert")
    public ResponseEntity<ApiResponse<AlertResponse>> createAlert(
            HttpServletRequest request,
            @Valid @RequestBody CreateAlertRequest createRequest) {
        UUID userId = extractUserId(request);
        return ResponseEntity.ok(ApiResponse.success(alertService.createAlert(userId, createRequest)));
    }

    @PutMapping("/{alertId}")
    @Operation(summary = "Update an existing alert")
    public ResponseEntity<ApiResponse<AlertResponse>> updateAlert(
            HttpServletRequest request,
            @PathVariable UUID alertId,
            @Valid @RequestBody CreateAlertRequest updateRequest) {
        UUID userId = extractUserId(request);
        return ResponseEntity.ok(ApiResponse.success(alertService.updateAlert(userId, alertId, updateRequest)));
    }

    @DeleteMapping("/{alertId}")
    @Operation(summary = "Delete an alert")
    public ResponseEntity<ApiResponse<Void>> deleteAlert(
            HttpServletRequest request,
            @PathVariable UUID alertId) {
        UUID userId = extractUserId(request);
        alertService.deleteAlert(userId, alertId);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    @PostMapping("/{alertId}/test")
    @Operation(summary = "Test webhook delivery for an alert")
    public ResponseEntity<ApiResponse<Void>> testWebhook(
            HttpServletRequest request,
            @PathVariable UUID alertId) {
        UUID userId = extractUserId(request);
        alertService.testWebhook(userId, alertId);
        return ResponseEntity.ok(ApiResponse.success(null));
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
