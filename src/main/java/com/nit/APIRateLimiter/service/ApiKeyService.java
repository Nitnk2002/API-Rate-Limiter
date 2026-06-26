package com.nit.APIRateLimiter.service;

import com.nit.APIRateLimiter.dto.request.CreateApiKeyRequest;
import com.nit.APIRateLimiter.dto.response.ApiKeyCreatedResponse;
import com.nit.APIRateLimiter.dto.response.ApiKeyResponse;
import com.nit.APIRateLimiter.entity.ApiKey;
import com.nit.APIRateLimiter.entity.Project;
import com.nit.APIRateLimiter.entity.User;
import com.nit.APIRateLimiter.exception.PlanLimitExceededException;
import com.nit.APIRateLimiter.exception.ResourceNotFoundException;
import com.nit.APIRateLimiter.mapper.ApiKeyMapper;
import com.nit.APIRateLimiter.repository.ApiKeyRepository;
import com.nit.APIRateLimiter.repository.ProjectRepository;
import com.nit.APIRateLimiter.repository.UserRepository;
import com.nit.APIRateLimiter.util.ApiKeyGenerator;
import com.nit.APIRateLimiter.util.PlanLimits;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ApiKeyService {

    private final ApiKeyRepository apiKeyRepository;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final ApiKeyMapper apiKeyMapper;
    private final EmailService emailService;

    public ApiKeyService(ApiKeyRepository apiKeyRepository, ProjectRepository projectRepository,
                         UserRepository userRepository, PasswordEncoder passwordEncoder,
                         ApiKeyMapper apiKeyMapper, EmailService emailService) {
        this.apiKeyRepository = apiKeyRepository;
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.apiKeyMapper = apiKeyMapper;
        this.emailService = emailService;
    }

    public List<ApiKeyResponse> listKeys(UUID userId) {
        return apiKeyRepository.findByUserId(userId).stream()
                .map(apiKeyMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public ApiKeyCreatedResponse generateKey(UUID userId, UUID projectId, CreateApiKeyRequest request) {
        User user = userRepository.findById(userId).orElseThrow();
        
        long currentKeyCount = apiKeyRepository.countByUserIdAndIsActiveTrue(userId);
        if (currentKeyCount >= PlanLimits.maxApiKeys(user.getPlan())) {
            throw new PlanLimitExceededException("Maximum API keys limit reached for your plan.");
        }

        Project project = projectRepository.findByIdAndUserIdAndIsDeletedFalse(projectId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));

        ApiKeyGenerator.GeneratedKey generated = ApiKeyGenerator.generate();

        ApiKey apiKey = ApiKey.builder()
                .name(request.getName())
                .keyPrefix(generated.prefix())
                .keyHash(passwordEncoder.encode(generated.rawKey()))
                .rateLimitOverride(request.getRateLimitOverride())
                .user(user)
                .project(project)
                .build();

        apiKey = apiKeyRepository.save(apiKey);
        
        emailService.sendApiKeyCreated(user, apiKey.getName());

        return ApiKeyCreatedResponse.builder()
                .apiKey(apiKeyMapper.toResponse(apiKey))
                .plaintextKey(generated.rawKey())
                .build();
    }

    @Transactional
    public void revokeKey(UUID userId, UUID keyId) {
        ApiKey apiKey = apiKeyRepository.findByIdAndUserId(keyId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("API Key not found"));
                
        apiKey.setIsActive(false);
        apiKeyRepository.save(apiKey);
        
        emailService.sendApiKeyRevoked(apiKey.getUser(), apiKey.getName());
    }

    @Transactional
    public ApiKeyCreatedResponse regenerateKey(UUID userId, UUID keyId) {
        ApiKey apiKey = apiKeyRepository.findByIdAndUserId(keyId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("API Key not found"));

        if (!apiKey.getIsActive()) {
            throw new IllegalArgumentException("Cannot regenerate a revoked API key.");
        }

        ApiKeyGenerator.GeneratedKey generated = ApiKeyGenerator.generate();
        
        apiKey.setKeyPrefix(generated.prefix());
        apiKey.setKeyHash(passwordEncoder.encode(generated.rawKey()));
        
        apiKey = apiKeyRepository.save(apiKey);
        
        // Optional: send email about regeneration
        emailService.sendApiKeyCreated(apiKey.getUser(), apiKey.getName() + " (Regenerated)");

        return ApiKeyCreatedResponse.builder()
                .apiKey(apiKeyMapper.toResponse(apiKey))
                .plaintextKey(generated.rawKey())
                .build();
    }
}
