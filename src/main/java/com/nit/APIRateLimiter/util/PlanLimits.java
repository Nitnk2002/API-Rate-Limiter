package com.nit.APIRateLimiter.util;

import com.nit.APIRateLimiter.enums.Plan;

public class PlanLimits {

    public static int maxProjects(Plan plan) {
        return switch (plan) {
            case FREE       -> 1;
            case PRO        -> 10;
            case ENTERPRISE -> Integer.MAX_VALUE;
        };
    }

    public static int maxRulesPerProject(Plan plan) {
        return switch (plan) {
            case FREE       -> 3;
            case PRO        -> 25;
            case ENTERPRISE -> Integer.MAX_VALUE;
        };
    }

    public static int maxApiKeys(Plan plan) {
        return switch (plan) {
            case FREE       -> 5;
            case PRO        -> 50;
            case ENTERPRISE -> Integer.MAX_VALUE;
        };
    }

    public static long maxRequestsPerMonth(Plan plan) {
        return switch (plan) {
            case FREE       -> 100_000L;
            case PRO        -> 5_000_000L;
            case ENTERPRISE -> Long.MAX_VALUE;
        };
    }

    public static int analyticsRetentionDays(Plan plan) {
        return switch (plan) {
            case FREE       -> 7;
            case PRO        -> 90;
            case ENTERPRISE -> 365;
        };
    }

    public static boolean webhooksEnabled(Plan plan) {
        return plan == Plan.PRO || plan == Plan.ENTERPRISE;
    }
}
