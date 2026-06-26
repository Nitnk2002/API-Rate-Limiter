package com.nit.APIRateLimiter.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nit.APIRateLimiter.entity.AuditLog;
import com.nit.APIRateLimiter.entity.User;
import com.nit.APIRateLimiter.repository.AuditLogRepository;
import com.nit.APIRateLimiter.repository.UserRepository;
import com.nit.APIRateLimiter.security.SecurityUtils;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;

import java.io.IOException;
import java.util.Optional;

@Component
public class AuditLogFilter extends OncePerRequestFilter {

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    public AuditLogFilter(AuditLogRepository auditLogRepository, UserRepository userRepository, ObjectMapper objectMapper) {
        this.auditLogRepository = auditLogRepository;
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String method = request.getMethod();
        if (method.equals("GET") || method.equals("OPTIONS") || request.getRequestURI().startsWith("/actuator/")) {
            filterChain.doFilter(request, response);
            return;
        }

        ContentCachingRequestWrapper requestWrapper = new ContentCachingRequestWrapper(request);
        filterChain.doFilter(requestWrapper, response);

        logAction(requestWrapper);
    }

    private void logAction(ContentCachingRequestWrapper request) {
        try {
            String email = SecurityUtils.getCurrentUserEmail();
            User user = null;
            if (email != null) {
                Optional<User> optionalUser = userRepository.findByEmail(email);
                if (optionalUser.isPresent()) {
                    user = optionalUser.get();
                }
            }

            String path = request.getRequestURI();
            String resource = deriveResourceFromPath(path);
            String resourceId = extractResourceId(path);

            // Do not log request body as it might contain sensitive info like passwords,
            // just logging the action is enough for basic auditing.
            AuditLog auditLog = AuditLog.builder()
                    .user(user)
                    .action(request.getMethod() + " " + path)
                    .resource(resource)
                    .resourceId(resourceId)
                    .ipAddress(getClientIp(request))
                    .userAgent(request.getHeader("User-Agent"))
                    .build();

            auditLogRepository.save(auditLog);
        } catch (Exception e) {
            logger.error("Failed to save audit log", e);
        }
    }

    private String deriveResourceFromPath(String path) {
        if (path.contains("/projects")) return "PROJECT";
        if (path.contains("/rules")) return "RATE_LIMIT_RULE";
        if (path.contains("/keys")) return "API_KEY";
        if (path.contains("/alerts")) return "ALERT";
        if (path.contains("/auth")) return "AUTH";
        if (path.contains("/user")) return "USER";
        if (path.contains("/billing")) return "BILLING";
        return "OTHER";
    }

    private String extractResourceId(String path) {
        String[] parts = path.split("/");
        for (String part : parts) {
            if (part.length() == 36 && part.split("-").length == 5) {
                return part; // looks like a UUID
            }
        }
        return null;
    }

    private String getClientIp(HttpServletRequest request) {
        String xfHeader = request.getHeader("X-Forwarded-For");
        if (xfHeader == null || xfHeader.isEmpty()) {
            return request.getRemoteAddr();
        }
        return xfHeader.split(",")[0];
    }
}
