package com.nit.APIRateLimiter.exception;

import java.util.Map;

public class PlanLimitExceededException extends RuntimeException {
    private final Map<String, Object> details;

    public PlanLimitExceededException(String message) {
        super(message);
        this.details = Map.of("upgradeUrl", "/pricing");
    }

    public Map<String, Object> getDetails() {
        return details;
    }
}
