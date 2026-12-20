package com.nit.APIRateLimiter.service;

import com.nit.APIRateLimiter.dto.request.ChangePasswordRequest;
import com.nit.APIRateLimiter.dto.request.UpdateUserRequest;
import com.nit.APIRateLimiter.dto.response.UserResponse;
import com.nit.APIRateLimiter.entity.AuditLog;
import com.nit.APIRateLimiter.entity.User;
import com.nit.APIRateLimiter.exception.ResourceNotFoundException;
import com.nit.APIRateLimiter.exception.ValidationException;
import com.nit.APIRateLimiter.repository.AuditLogRepository;
import com.nit.APIRateLimiter.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, AuditLogRepository auditLogRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public UserResponse getUserProfile(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return mapToResponse(user);
    }

    @Transactional
    public UserResponse updateUserProfile(UUID userId, UpdateUserRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!user.getEmail().equals(request.getEmail()) && userRepository.existsByEmail(request.getEmail())) {
            throw new ValidationException("Email is already in use", Map.of("email", "Email is already taken"));
        }

        user.setName(request.getName());
        user.setEmail(request.getEmail());
        
        if (request.getCompanyName() != null) {
            user.setCompanyName(request.getCompanyName());
        }
        if (request.getPosition() != null) {
            user.setPosition(request.getPosition());
        }
        
        user = userRepository.save(user);
        return mapToResponse(user);
    }

    @Transactional
    public void changePassword(UUID userId, ChangePasswordRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new ValidationException("Invalid current password", Map.of("currentPassword", "Incorrect password"));
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
    }

    @Transactional
    public void deleteAccount(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        // Soft delete or anonymize based on compliance requirements. 
        // We'll fully delete here which cascades via DB foreign keys.
        userRepository.delete(user);
        
        // You might also want to cancel Stripe subscriptions here via billingService
    }

    public List<AuditLog> getAuditLogs(UUID userId) {
        return auditLogRepository.findTop100ByUserIdOrderByCreatedAtDesc(userId);
    }

    private UserResponse mapToResponse(User user) {
        return UserResponse.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .imageUrl(user.getImageUrl())
                .plan(user.getPlan())
                .companyName(user.getCompanyName())
                .position(user.getPosition())
                .build();
    }
}
