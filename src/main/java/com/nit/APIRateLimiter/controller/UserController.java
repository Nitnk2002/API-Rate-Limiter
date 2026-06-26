package com.nit.APIRateLimiter.controller;

import com.nit.APIRateLimiter.dto.request.ChangePasswordRequest;
import com.nit.APIRateLimiter.dto.request.UpdateUserRequest;
import com.nit.APIRateLimiter.dto.response.UserResponse;
import com.nit.APIRateLimiter.entity.AuditLog;
import com.nit.APIRateLimiter.security.JwtTokenProvider;
import com.nit.APIRateLimiter.service.UserService;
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
@RequestMapping("/api/v1/user")
@Tag(name = "User Profile", description = "Endpoints for managing user profile and settings")
@SecurityRequirement(name = "bearerAuth")
public class UserController {

    private final UserService userService;
    private final JwtTokenProvider tokenProvider;

    public UserController(UserService userService, JwtTokenProvider tokenProvider) {
        this.userService = userService;
        this.tokenProvider = tokenProvider;
    }

    @GetMapping("/me")
    @Operation(summary = "Get current user profile")
    public ResponseEntity<ApiResponse<UserResponse>> getProfile(HttpServletRequest request) {
        UUID userId = extractUserId(request);
        return ResponseEntity.ok(ApiResponse.success(userService.getUserProfile(userId)));
    }

    @PutMapping("/me")
    @Operation(summary = "Update user profile")
    public ResponseEntity<ApiResponse<UserResponse>> updateProfile(
            HttpServletRequest request,
            @Valid @RequestBody UpdateUserRequest updateRequest) {
        UUID userId = extractUserId(request);
        return ResponseEntity.ok(ApiResponse.success(userService.updateUserProfile(userId, updateRequest)));
    }

    @PostMapping("/me/password")
    @Operation(summary = "Change password")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            HttpServletRequest request,
            @Valid @RequestBody ChangePasswordRequest passwordRequest) {
        UUID userId = extractUserId(request);
        userService.changePassword(userId, passwordRequest);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    @GetMapping("/me/audit-logs")
    @Operation(summary = "Get user audit logs")
    public ResponseEntity<ApiResponse<List<AuditLog>>> getAuditLogs(HttpServletRequest request) {
        UUID userId = extractUserId(request);
        return ResponseEntity.ok(ApiResponse.success(userService.getAuditLogs(userId)));
    }

    @DeleteMapping("/me")
    @Operation(summary = "Delete user account")
    public ResponseEntity<ApiResponse<Void>> deleteAccount(HttpServletRequest request) {
        UUID userId = extractUserId(request);
        userService.deleteAccount(userId);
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
