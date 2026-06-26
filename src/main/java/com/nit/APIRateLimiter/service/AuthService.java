package com.nit.APIRateLimiter.service;

import com.nit.APIRateLimiter.dto.request.LoginRequest;
import com.nit.APIRateLimiter.dto.request.RegisterRequest;
import com.nit.APIRateLimiter.dto.response.AuthResponse;
import com.nit.APIRateLimiter.dto.response.UserResponse;
import com.nit.APIRateLimiter.entity.User;
import com.nit.APIRateLimiter.enums.Plan;
import com.nit.APIRateLimiter.exception.ApiException;
import com.nit.APIRateLimiter.exception.ResourceNotFoundException;
import com.nit.APIRateLimiter.exception.UnauthorizedException;
import com.nit.APIRateLimiter.exception.ValidationException;
import com.nit.APIRateLimiter.repository.UserRepository;
import com.nit.APIRateLimiter.security.JwtTokenProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final EmailService emailService;
    private final StringRedisTemplate redisTemplate;

    public AuthService(AuthenticationManager authenticationManager, UserRepository userRepository,
                       PasswordEncoder passwordEncoder, JwtTokenProvider tokenProvider,
                       EmailService emailService, StringRedisTemplate redisTemplate) {
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
        this.emailService = emailService;
        this.redisTemplate = redisTemplate;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new ValidationException("Email is already in use", Map.of("email", "Email already registered"));
        }

        User user = User.builder()
                .name(request.getName())
                .email(request.getEmail())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .plan(Plan.FREE)
                .isActive(true)
                .build();

        user = userRepository.save(user);
        
        emailService.sendWelcome(user);

        return generateAuthResponse(user);
    }

    public AuthResponse login(LoginRequest request) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword())
            );

            UserDetails userDetails = (UserDetails) authentication.getPrincipal();
            User user = userRepository.findByEmail(userDetails.getUsername())
                    .orElseThrow(() -> new ResourceNotFoundException("User not found"));

            return generateAuthResponse(user);
        } catch (Exception e) {
            throw new UnauthorizedException("Invalid email or password");
        }
    }

    public AuthResponse refresh(String refreshToken) {
        if (refreshToken == null || !tokenProvider.validateToken(refreshToken)) {
            throw new UnauthorizedException("Invalid refresh token");
        }

        UUID userId = tokenProvider.extractUserId(refreshToken);
        
        // Verify token exists in Redis
        String storedToken = redisTemplate.opsForValue().get("session:" + userId);
        if (storedToken == null || !storedToken.equals(refreshToken)) {
            throw new UnauthorizedException("Session expired or revoked");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        return generateAuthResponse(user);
    }

    public void logout(UUID userId) {
        redisTemplate.delete("session:" + userId);
    }

    private AuthResponse generateAuthResponse(User user) {
        // We need a UserDetails object for the token generator
        UserDetails userDetails = org.springframework.security.core.userdetails.User
                .withUsername(user.getEmail())
                .password("")
                .authorities("USER")
                .build();

        String accessToken = tokenProvider.generateToken(userDetails, user.getId(), user.getPlan().name());
        String refreshToken = tokenProvider.generateRefreshToken(user.getId());

        // Store refresh token in Redis for 30 days
        redisTemplate.opsForValue().set("session:" + user.getId(), refreshToken, 30, TimeUnit.DAYS);

        UserResponse userResponse = UserResponse.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .imageUrl(user.getImageUrl())
                .plan(user.getPlan())
                .build();

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .user(userResponse)
                .build();
    }
}
