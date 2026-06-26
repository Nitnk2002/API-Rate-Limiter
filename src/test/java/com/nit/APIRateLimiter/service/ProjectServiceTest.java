package com.nit.APIRateLimiter.service;

import com.nit.APIRateLimiter.dto.request.CreateProjectRequest;
import com.nit.APIRateLimiter.dto.response.ProjectResponse;
import com.nit.APIRateLimiter.entity.Project;
import com.nit.APIRateLimiter.entity.User;
import com.nit.APIRateLimiter.enums.Plan;
import com.nit.APIRateLimiter.exception.PlanLimitExceededException;
import com.nit.APIRateLimiter.mapper.ProjectMapper;
import com.nit.APIRateLimiter.repository.ProjectRepository;
import com.nit.APIRateLimiter.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class ProjectServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ProjectMapper projectMapper;

    @InjectMocks
    private ProjectService projectService;

    @Test
    void createProject_Success() {
        UUID userId = UUID.randomUUID();
        User user = User.builder().id(userId).plan(Plan.FREE).build();
        
        CreateProjectRequest request = new CreateProjectRequest();
        request.setName("My API");
        
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(projectRepository.countByUserIdAndIsDeletedFalse(userId)).thenReturn(0L);
        when(projectRepository.existsBySlug("my-api")).thenReturn(false);
        
        Project savedProject = Project.builder()
                .id(UUID.randomUUID())
                .name("My API")
                .slug("my-api")
                .user(user)
                .build();
                
        ProjectResponse mappedResponse = ProjectResponse.builder().name("My API").slug("my-api").build();
        
        when(projectRepository.save(any(Project.class))).thenReturn(savedProject);
        when(projectMapper.toResponse(savedProject)).thenReturn(mappedResponse);
        
        ProjectResponse response = projectService.createProject(userId, request);
        
        assertNotNull(response);
        assertEquals("my-api", response.getSlug());
        verify(projectRepository).save(any(Project.class));
    }

    @Test
    void createProject_PlanLimitExceeded_ThrowsException() {
        UUID userId = UUID.randomUUID();
        User user = User.builder().id(userId).plan(Plan.FREE).build(); // Free limit is 1 project
        
        CreateProjectRequest request = new CreateProjectRequest();
        request.setName("My API 2");
        
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(projectRepository.countByUserIdAndIsDeletedFalse(userId)).thenReturn(1L); // Already has 1
        
        assertThrows(PlanLimitExceededException.class, () -> projectService.createProject(userId, request));
        verify(projectRepository, never()).save(any());
    }
}
