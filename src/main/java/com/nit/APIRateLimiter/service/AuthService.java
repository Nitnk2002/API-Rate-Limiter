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

import java.security.SecureRandom;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class AuthService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int MAX_OTP_ATTEMPTS = 5;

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
        Optional<User> existingUserOpt = userRepository.findByEmail(request.getEmail());
        User user;

        if (existingUserOpt.isPresent()) {
            user = existingUserOpt.get();
            if (user.getIsActive()) {
                throw new ValidationException("Email is already in use", Map.of("email", "Email already registered"));
            } else {
                // Update details for unverified user and resend OTP
                user.setName(request.getName());
                user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
            }
        } else {
            user = User.builder()
                    .name(request.getName())
                    .email(request.getEmail())
                    .passwordHash(passwordEncoder.encode(request.getPassword()))
                    .plan(Plan.FREE)
                    .isActive(false) // Set to false pending OTP validation
                    .build();
        }

        user = userRepository.save(user);
        
        // Generate and send OTP
        String otp = generateOtp();
        redisTemplate.opsForValue().set("otp_register:" + user.getEmail(), otp, 15, TimeUnit.MINUTES);
        redisTemplate.delete("otp_attempts:" + user.getEmail());
        emailService.sendOtpEmail(user, otp);

        // Return user info without tokens
        return AuthResponse.builder()
                .user(UserResponse.builder()
                        .id(user.getId())
                        .email(user.getEmail())
                        .name(user.getName())
                        .plan(user.getPlan())
                        .build())
                .build();
    }

    @Transactional
    public AuthResponse verifyOtp(String email, String otp) {
        String otpKey = "otp_register:" + email;
        String attemptsKey = "otp_attempts:" + email;
        String storedOtp = redisTemplate.opsForValue().get(otpKey);
        if (storedOtp == null) {
            throw new ValidationException("Invalid or expired OTP", Map.of("otp", "OTP is invalid"));
        }

        if (!storedOtp.equals(otp)) {
            Long attempts = redisTemplate.opsForValue().increment(attemptsKey);
            if (attempts != null && attempts == 1L) {
                redisTemplate.expire(attemptsKey, 15, TimeUnit.MINUTES);
            }
            if (attempts != null && attempts >= MAX_OTP_ATTEMPTS) {
                redisTemplate.delete(otpKey);
                redisTemplate.delete(attemptsKey);
                throw new ValidationException("Too many failed OTP attempts. Please request a new code.",
                        Map.of("otp", "OTP invalidated after too many failed attempts"));
            }
            throw new ValidationException("Invalid or expired OTP", Map.of("otp", "OTP is invalid"));
        }

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        user.setIsActive(true);
        userRepository.save(user);
        redisTemplate.delete(otpKey);
        redisTemplate.delete(attemptsKey);

        // Send welcome email upon successful verification
        emailService.sendWelcome(user);

        return generateAuthResponse(user);
    }

    public void resendOtp(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (user.getIsActive()) {
            throw new ValidationException("Email already verified", Map.of("email", "Already active"));
        }

        String otp = generateOtp();
        redisTemplate.opsForValue().set("otp_register:" + email, otp, 15, TimeUnit.MINUTES);
        redisTemplate.delete("otp_attempts:" + email);
        emailService.sendOtpEmail(user, otp);
    }

    private String generateOtp() {
        return String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
    }

    public AuthResponse login(LoginRequest request) {
        Optional<User> userOpt = userRepository.findByEmail(request.getEmail());
        if (userOpt.isPresent() && !userOpt.get().getIsActive()) {
            throw new UnauthorizedException("Email not verified. Please try signing up again to receive a new verification code.");
        }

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
                .companyName(user.getCompanyName())
                .position(user.getPosition())
                .build();

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .user(userResponse)
                .build();
    }
    public void forgotPassword(String email) {
        userRepository.findByEmail(email).ifPresent(user -> {
            String token = UUID.randomUUID().toString();
            redisTemplate.opsForValue().set(
                    "pwd_reset:" + token,
                    user.getId().toString(),
                    15,
                    TimeUnit.MINUTES
            );
            emailService.sendPasswordReset(user, token);
        });
    }

    @Transactional
    public void resetPassword(String token, String newPassword) {
        String userIdStr = redisTemplate.opsForValue().get("pwd_reset:" + token);
        if (userIdStr == null) {
            throw new ValidationException("Token is invalid or expired", Map.of("token", "Invalid token"));
        }

        UUID userId = UUID.fromString(userIdStr);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        // Invalidate token
        redisTemplate.delete("pwd_reset:" + token);
    }
}
