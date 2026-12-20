package com.nit.APIRateLimiter.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final RateLimitInterceptor rateLimitInterceptor;

    public WebConfig(RateLimitInterceptor rateLimitInterceptor) {
        this.rateLimitInterceptor = rateLimitInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // Apply this rate limiter to all URLs, but exclude the UI management endpoints
        registry.addInterceptor(rateLimitInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                    "/api/v1/auth/**",
                    "/api/v1/user/**",
                    "/api/v1/projects/**",
                    "/api/v1/keys/**",
                    "/api/v1/rules/**",
                    "/api/v1/analytics/**",
                    "/api/v1/alerts/**",
                    "/api/v1/billing/**",
                    "/api/v1/sdk/**"
                );
    }
}
