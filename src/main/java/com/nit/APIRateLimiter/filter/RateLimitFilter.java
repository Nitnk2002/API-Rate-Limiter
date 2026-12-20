package com.nit.APIRateLimiter.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nit.APIRateLimiter.security.SecurityUtils;
import com.nit.APIRateLimiter.util.ApiResponse;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);

    private final ProxyManager<byte[]> proxyManager;
    private final BucketConfiguration anonApiLimit;
    private final BucketConfiguration authApiLimit;
    private final ObjectMapper objectMapper;

    public RateLimitFilter(ProxyManager<byte[]> proxyManager,
                           @Qualifier("anonApiLimit") BucketConfiguration anonApiLimit,
                           @Qualifier("authApiLimit") BucketConfiguration authApiLimit,
                           ObjectMapper objectMapper) {
        this.proxyManager = proxyManager;
        this.anonApiLimit = anonApiLimit;
        this.authApiLimit = authApiLimit;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String path = request.getRequestURI();
        if (path.startsWith("/api/v1/billing/webhook") || path.startsWith("/actuator/")) {
            filterChain.doFilter(request, response);
            return;
        }

        String email = SecurityUtils.getCurrentUserEmail();
        boolean isAuthenticated = email != null;

        String key = isAuthenticated ? "rate_limit:user:" + email : "rate_limit:ip:" + getClientIp(request);
        byte[] keyBytes = key.getBytes(StandardCharsets.UTF_8);

        BucketConfiguration config = isAuthenticated ? authApiLimit : anonApiLimit;

        ConsumptionProbe probe;
        try {
            var bucket = proxyManager.builder().build(keyBytes, () -> config);
            probe = bucket.tryConsumeAndReturnRemaining(1);
        } catch (Exception e) {
            // Fail open if Redis is temporarily unavailable so normal traffic is not blocked
            log.warn("Rate limiter Redis unavailable, failing open: {}", e.getMessage());
            filterChain.doFilter(request, response);
            return;
        }

        if (probe.isConsumed()) {
            response.setHeader("X-Rate-Limit-Remaining", String.valueOf(probe.getRemainingTokens()));
            filterChain.doFilter(request, response);
        } else {
            long waitForRefill = probe.getNanosToWaitForRefill() / 1_000_000_000;
            response.setHeader("X-Rate-Limit-Retry-After-Seconds", String.valueOf(waitForRefill));
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);

            ApiResponse<Void> apiResponse = ApiResponse.error("RATE_LIMITED", "Too many requests. Please try again later.");
            response.getWriter().write(objectMapper.writeValueAsString(apiResponse));
        }
    }

    private String getClientIp(HttpServletRequest request) {
        // Relies on server.forward-headers-strategy=native so only trusted proxies resolve forwarded IPs
        return request.getRemoteAddr();
    }
}
