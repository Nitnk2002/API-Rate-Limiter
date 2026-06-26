package com.nit.APIRateLimiter.service;

import com.nit.APIRateLimiter.dto.request.CreateRuleRequest;
import com.nit.APIRateLimiter.dto.response.RuleResponse;
import com.nit.APIRateLimiter.entity.Project;
import com.nit.APIRateLimiter.entity.RateLimitRule;
import com.nit.APIRateLimiter.exception.PlanLimitExceededException;
import com.nit.APIRateLimiter.exception.ResourceNotFoundException;
import com.nit.APIRateLimiter.exception.UnauthorizedException;
import com.nit.APIRateLimiter.mapper.RuleMapper;
import com.nit.APIRateLimiter.repository.ProjectRepository;
import com.nit.APIRateLimiter.repository.RateLimitRuleRepository;
import com.nit.APIRateLimiter.util.PlanLimits;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class RateLimitRuleService {

    private final RateLimitRuleRepository ruleRepository;
    private final ProjectRepository projectRepository;
    private final RuleMapper ruleMapper;

    public RateLimitRuleService(RateLimitRuleRepository ruleRepository, ProjectRepository projectRepository, RuleMapper ruleMapper) {
        this.ruleRepository = ruleRepository;
        this.projectRepository = projectRepository;
        this.ruleMapper = ruleMapper;
    }

    public List<RuleResponse> listRules(UUID userId, UUID projectId) {
        validateProjectOwnership(userId, projectId);
        return ruleRepository.findByProjectId(projectId).stream()
                .map(ruleMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    @CacheEvict(value = "cache:rules", key = "#projectId")
    public RuleResponse createRule(UUID userId, UUID projectId, CreateRuleRequest request) {
        Project project = validateProjectOwnership(userId, projectId);

        long currentRuleCount = ruleRepository.countByProjectId(projectId);
        if (currentRuleCount >= PlanLimits.maxRulesPerProject(project.getUser().getPlan())) {
            throw new PlanLimitExceededException("Maximum rule limit reached for this project under your plan.");
        }

        RateLimitRule rule = RateLimitRule.builder()
                .name(request.getName())
                .keyPattern(request.getKeyPattern())
                .limitPerWindow(request.getLimitPerWindow())
                .windowSeconds(request.getWindowSeconds())
                .algorithm(request.getAlgorithm())
                .project(project)
                .build();

        rule = ruleRepository.save(rule);
        return ruleMapper.toResponse(rule);
    }

    @Transactional
    @CacheEvict(value = "cache:rules", key = "#result.projectId")
    public RuleResponse updateRule(UUID userId, UUID ruleId, CreateRuleRequest request) {
        RateLimitRule rule = ruleRepository.findById(ruleId)
                .orElseThrow(() -> new ResourceNotFoundException("Rule not found"));
                
        validateProjectOwnership(userId, rule.getProject().getId());

        rule.setName(request.getName());
        rule.setKeyPattern(request.getKeyPattern());
        rule.setLimitPerWindow(request.getLimitPerWindow());
        rule.setWindowSeconds(request.getWindowSeconds());
        rule.setAlgorithm(request.getAlgorithm());

        rule = ruleRepository.save(rule);
        return ruleMapper.toResponse(rule);
    }

    @Transactional
    @CacheEvict(value = "cache:rules", allEntries = true) // Specific key eviction can be improved
    public void deleteRule(UUID userId, UUID ruleId) {
        RateLimitRule rule = ruleRepository.findById(ruleId)
                .orElseThrow(() -> new ResourceNotFoundException("Rule not found"));
                
        validateProjectOwnership(userId, rule.getProject().getId());
        ruleRepository.delete(rule);
    }

    @Transactional
    @CacheEvict(value = "cache:rules", allEntries = true)
    public RuleResponse toggleRule(UUID userId, UUID ruleId) {
        RateLimitRule rule = ruleRepository.findById(ruleId)
                .orElseThrow(() -> new ResourceNotFoundException("Rule not found"));
                
        validateProjectOwnership(userId, rule.getProject().getId());
        
        rule.setIsActive(!rule.getIsActive());
        rule = ruleRepository.save(rule);
        return ruleMapper.toResponse(rule);
    }

    private Project validateProjectOwnership(UUID userId, UUID projectId) {
        return projectRepository.findByIdAndUserIdAndIsDeletedFalse(projectId, userId)
                .orElseThrow(() -> new UnauthorizedException("You do not have access to this project"));
    }
}
