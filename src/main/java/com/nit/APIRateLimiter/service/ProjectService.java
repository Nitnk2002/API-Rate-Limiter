package com.nit.APIRateLimiter.service;

import com.nit.APIRateLimiter.dto.request.CreateProjectRequest;
import com.nit.APIRateLimiter.dto.response.ProjectResponse;
import com.nit.APIRateLimiter.entity.Project;
import com.nit.APIRateLimiter.entity.User;
import com.nit.APIRateLimiter.exception.ApiException;
import com.nit.APIRateLimiter.exception.PlanLimitExceededException;
import com.nit.APIRateLimiter.exception.ResourceNotFoundException;
import com.nit.APIRateLimiter.mapper.ProjectMapper;
import com.nit.APIRateLimiter.repository.ProjectRepository;
import com.nit.APIRateLimiter.repository.UserRepository;
import com.nit.APIRateLimiter.util.PlanLimits;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final ProjectMapper projectMapper;

    public ProjectService(ProjectRepository projectRepository, UserRepository userRepository, ProjectMapper projectMapper) {
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.projectMapper = projectMapper;
    }

    public List<ProjectResponse> listProjects(UUID userId) {
        return projectRepository.findByUserIdAndIsDeletedFalse(userId).stream()
                .map(projectMapper::toResponse)
                .collect(Collectors.toList());
    }

    public ProjectResponse getProject(UUID userId, UUID projectId) {
        Project project = projectRepository.findByIdAndUserIdAndIsDeletedFalse(projectId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
        return projectMapper.toResponse(project);
    }

    @Transactional
    public ProjectResponse createProject(UUID userId, CreateProjectRequest request) {
        User user = userRepository.findById(userId).orElseThrow();

        long currentProjectCount = projectRepository.countByUserIdAndIsDeletedFalse(userId);
        if (currentProjectCount >= PlanLimits.maxProjects(user.getPlan())) {
            throw new PlanLimitExceededException("Maximum project limit reached for your plan.");
        }

        String slug = generateSlug(request.getName());
        if (projectRepository.existsBySlug(slug)) {
            slug = slug + "-" + UUID.randomUUID().toString().substring(0, 8);
        }

        Project project = Project.builder()
                .name(request.getName())
                .description(request.getDescription())
                .slug(slug)
                .user(user)
                .build();

        project = projectRepository.save(project);
        return projectMapper.toResponse(project);
    }

    @Transactional
    public ProjectResponse updateProject(UUID userId, UUID projectId, CreateProjectRequest request) {
        Project project = projectRepository.findByIdAndUserIdAndIsDeletedFalse(projectId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));

        project.setName(request.getName());
        project.setDescription(request.getDescription());
        
        project = projectRepository.save(project);
        return projectMapper.toResponse(project);
    }

    @Transactional
    public void deleteProject(UUID userId, UUID projectId) {
        Project project = projectRepository.findByIdAndUserIdAndIsDeletedFalse(projectId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));

        project.setIsDeleted(true);
        projectRepository.save(project);
    }

    private String generateSlug(String name) {
        if (name == null) return "project";
        return name.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("-$", "");
    }
}
