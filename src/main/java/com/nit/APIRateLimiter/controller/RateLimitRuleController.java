package com.nit.APIRateLimiter.controller;

import com.nit.APIRateLimiter.dto.request.CreateRuleRequest;
import com.nit.APIRateLimiter.dto.response.RuleResponse;
import com.nit.APIRateLimiter.security.JwtTokenProvider;
import com.nit.APIRateLimiter.service.RateLimitRuleService;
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
@RequestMapping("/api/v1/projects/{projectId}/rules")
@Tag(name = "Rate Limit Rules", description = "Endpoints for managing rules within a project")
@SecurityRequirement(name = "bearerAuth")
public class RateLimitRuleController {

    private final RateLimitRuleService ruleService;
    private final JwtTokenProvider tokenProvider;

    public RateLimitRuleController(RateLimitRuleService ruleService, JwtTokenProvider tokenProvider) {
        this.ruleService = ruleService;
        this.tokenProvider = tokenProvider;
    }

    @GetMapping
    @Operation(summary = "List all rules for a project")
    public ResponseEntity<ApiResponse<List<RuleResponse>>> listRules(
            HttpServletRequest request,
            @PathVariable UUID projectId) {
        UUID userId = extractUserId(request);
        return ResponseEntity.ok(ApiResponse.success(ruleService.listRules(userId, projectId)));
    }

    @PostMapping
    @Operation(summary = "Create a new rate limit rule")
    public ResponseEntity<ApiResponse<RuleResponse>> createRule(
            HttpServletRequest request,
            @PathVariable UUID projectId,
            @Valid @RequestBody CreateRuleRequest createRequest) {
        UUID userId = extractUserId(request);
        return ResponseEntity.ok(ApiResponse.success(ruleService.createRule(userId, projectId, createRequest)));
    }

    @PutMapping("/{ruleId}")
    @Operation(summary = "Update an existing rule")
    public ResponseEntity<ApiResponse<RuleResponse>> updateRule(
            HttpServletRequest request,
            @PathVariable UUID projectId,
            @PathVariable UUID ruleId,
            @Valid @RequestBody CreateRuleRequest updateRequest) {
        UUID userId = extractUserId(request);
        // We validate projectId inside service as well
        return ResponseEntity.ok(ApiResponse.success(ruleService.updateRule(userId, ruleId, updateRequest)));
    }

    @DeleteMapping("/{ruleId}")
    @Operation(summary = "Delete a rule")
    public ResponseEntity<ApiResponse<Void>> deleteRule(
            HttpServletRequest request,
            @PathVariable UUID projectId,
            @PathVariable UUID ruleId) {
        UUID userId = extractUserId(request);
        ruleService.deleteRule(userId, ruleId);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    @PatchMapping("/{ruleId}/toggle")
    @Operation(summary = "Toggle rule status (active/inactive)")
    public ResponseEntity<ApiResponse<RuleResponse>> toggleRule(
            HttpServletRequest request,
            @PathVariable UUID projectId,
            @PathVariable UUID ruleId) {
        UUID userId = extractUserId(request);
        return ResponseEntity.ok(ApiResponse.success(ruleService.toggleRule(userId, ruleId)));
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
