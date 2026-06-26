package com.nit.APIRateLimiter.dto.response;

import com.nit.APIRateLimiter.enums.Plan;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillingStatusResponse {
    private Plan currentPlan;
    private String stripeSubscriptionId;
    private boolean isPastDue;
}
