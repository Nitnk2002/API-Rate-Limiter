package com.nit.APIRateLimiter.controller;

import com.nit.APIRateLimiter.dto.request.CreateProjectRequest;
import com.nit.APIRateLimiter.dto.response.ProjectResponse;
import com.nit.APIRateLimiter.security.JwtTokenProvider;
import com.nit.APIRateLimiter.service.ProjectService;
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
@RequestMapping("/api/v1/projects")
@Tag(name = "Projects", description = "Endpoints for managing projects")
@SecurityRequirement(name = "bearerAuth")
public class ProjectController {

    private final ProjectService projectService;
    private final JwtTokenProvider tokenProvider;

    public ProjectController(ProjectService projectService, JwtTokenProvider tokenProvider) {
        this.projectService = projectService;
        this.tokenProvider = tokenProvider;
    }

    @GetMapping
    @Operation(summary = "List all projects for current user")
    public ResponseEntity<ApiResponse<List<ProjectResponse>>> listProjects(HttpServletRequest request) {
        UUID userId = extractUserId(request);
        return ResponseEntity.ok(ApiResponse.success(projectService.listProjects(userId)));
    }

    @PostMapping
    @Operation(summary = "Create a new project")
    public ResponseEntity<ApiResponse<ProjectResponse>> createProject(
            HttpServletRequest request,
            @Valid @RequestBody CreateProjectRequest createRequest) {
        UUID userId = extractUserId(request);
        return ResponseEntity.ok(ApiResponse.success(projectService.createProject(userId, createRequest)));
    }

    @GetMapping("/{projectId}")
    @Operation(summary = "Get project details")
    public ResponseEntity<ApiResponse<ProjectResponse>> getProject(
            HttpServletRequest request,
            @PathVariable UUID projectId) {
        UUID userId = extractUserId(request);
        return ResponseEntity.ok(ApiResponse.success(projectService.getProject(userId, projectId)));
    }

    @PutMapping("/{projectId}")
    @Operation(summary = "Update a project")
    public ResponseEntity<ApiResponse<ProjectResponse>> updateProject(
            HttpServletRequest request,
            @PathVariable UUID projectId,
            @Valid @RequestBody CreateProjectRequest updateRequest) {
        UUID userId = extractUserId(request);
        return ResponseEntity.ok(ApiResponse.success(projectService.updateProject(userId, projectId, updateRequest)));
    }

    @DeleteMapping("/{projectId}")
    @Operation(summary = "Delete a project (soft delete)")
    public ResponseEntity<ApiResponse<Void>> deleteProject(
            HttpServletRequest request,
            @PathVariable UUID projectId) {
        UUID userId = extractUserId(request);
        projectService.deleteProject(userId, projectId);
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
