package com.nit.APIRateLimiter.controller;

import com.nit.APIRateLimiter.dto.request.CreateApiKeyRequest;
import com.nit.APIRateLimiter.dto.response.ApiKeyCreatedResponse;
import com.nit.APIRateLimiter.dto.response.ApiKeyResponse;
import com.nit.APIRateLimiter.security.JwtTokenProvider;
import com.nit.APIRateLimiter.service.ApiKeyService;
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
@RequestMapping("/api/v1")
@Tag(name = "API Keys", description = "Endpoints for managing API keys")
@SecurityRequirement(name = "bearerAuth")
public class ApiKeyController {

    private final ApiKeyService apiKeyService;
    private final JwtTokenProvider tokenProvider;

    public ApiKeyController(ApiKeyService apiKeyService, JwtTokenProvider tokenProvider) {
        this.apiKeyService = apiKeyService;
        this.tokenProvider = tokenProvider;
    }

    @GetMapping("/keys")
    @Operation(summary = "List all API keys for user")
    public ResponseEntity<ApiResponse<List<ApiKeyResponse>>> listKeys(HttpServletRequest request) {
        UUID userId = extractUserId(request);
        return ResponseEntity.ok(ApiResponse.success(apiKeyService.listKeys(userId)));
    }

    @PostMapping("/projects/{projectId}/keys")
    @Operation(summary = "Create a new API key for a project")
    public ResponseEntity<ApiResponse<ApiKeyCreatedResponse>> createKey(
            HttpServletRequest request,
            @PathVariable UUID projectId,
            @Valid @RequestBody CreateApiKeyRequest createRequest) {
        UUID userId = extractUserId(request);
        return ResponseEntity.ok(ApiResponse.success(apiKeyService.generateKey(userId, projectId, createRequest)));
    }

    @DeleteMapping("/keys/{keyId}")
    @Operation(summary = "Revoke an API key")
    public ResponseEntity<ApiResponse<Void>> revokeKey(
            HttpServletRequest request,
            @PathVariable UUID keyId) {
        UUID userId = extractUserId(request);
        apiKeyService.revokeKey(userId, keyId);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    @PostMapping("/keys/{keyId}/regenerate")
    @Operation(summary = "Regenerate an existing API key")
    public ResponseEntity<ApiResponse<ApiKeyCreatedResponse>> regenerateKey(
            HttpServletRequest request,
            @PathVariable UUID keyId) {
        UUID userId = extractUserId(request);
        return ResponseEntity.ok(ApiResponse.success(apiKeyService.regenerateKey(userId, keyId)));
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
