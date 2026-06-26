package com.nit.APIRateLimiter.service;

import com.nit.APIRateLimiter.dto.request.CreateRuleRequest;
import com.nit.APIRateLimiter.dto.response.RuleResponse;
import com.nit.APIRateLimiter.entity.Project;
import com.nit.APIRateLimiter.entity.RateLimitRule;
import com.nit.APIRateLimiter.entity.User;
import com.nit.APIRateLimiter.enums.Plan;
import com.nit.APIRateLimiter.enums.RuleAlgorithm;
import com.nit.APIRateLimiter.exception.UnauthorizedException;
import com.nit.APIRateLimiter.mapper.RuleMapper;
import com.nit.APIRateLimiter.repository.ProjectRepository;
import com.nit.APIRateLimiter.repository.RateLimitRuleRepository;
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
public class RateLimitRuleServiceTest {

    @Mock
    private RateLimitRuleRepository ruleRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private RuleMapper ruleMapper;

    @InjectMocks
    private RateLimitRuleService ruleService;

    @Test
    void createRule_Success() {
        UUID userId = UUID.randomUUID();
        UUID projectId = UUID.randomUUID();
        
        User user = User.builder().id(userId).plan(Plan.PRO).build();
        Project project = Project.builder().id(projectId).user(user).build();
        
        CreateRuleRequest request = new CreateRuleRequest();
        request.setName("Global Limit");
        request.setLimitPerWindow(100);
        request.setWindowSeconds(60);
        request.setAlgorithm(RuleAlgorithm.TOKEN_BUCKET);
        
        when(projectRepository.findByIdAndUserIdAndIsDeletedFalse(projectId, userId)).thenReturn(Optional.of(project));
        when(ruleRepository.countByProjectId(projectId)).thenReturn(5L);
        
        RateLimitRule savedRule = RateLimitRule.builder()
                .id(UUID.randomUUID())
                .name("Global Limit")
                .limitPerWindow(100)
                .build();
                
        RuleResponse mappedResponse = RuleResponse.builder().name("Global Limit").limitPerWindow(100).build();
        
        when(ruleRepository.save(any())).thenReturn(savedRule);
        when(ruleMapper.toResponse(savedRule)).thenReturn(mappedResponse);
        
        RuleResponse response = ruleService.createRule(userId, projectId, request);
        
        assertNotNull(response);
        assertEquals(100, response.getLimitPerWindow());
        verify(ruleRepository).save(any(RateLimitRule.class));
    }

    @Test
    void createRule_UnauthorizedProjectAccess_ThrowsException() {
        UUID userId = UUID.randomUUID();
        UUID projectId = UUID.randomUUID();
        
        CreateRuleRequest request = new CreateRuleRequest();
        
        when(projectRepository.findByIdAndUserIdAndIsDeletedFalse(projectId, userId)).thenReturn(Optional.empty());
        
        assertThrows(UnauthorizedException.class, () -> ruleService.createRule(userId, projectId, request));
        verify(ruleRepository, never()).save(any());
    }
}
