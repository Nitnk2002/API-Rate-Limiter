package com.nit.APIRateLimiter.controller;

import com.nit.APIRateLimiter.dto.response.BillingStatusResponse;
import com.nit.APIRateLimiter.dto.response.InvoiceResponse;
import com.nit.APIRateLimiter.security.JwtTokenProvider;
import com.nit.APIRateLimiter.service.BillingService;
import com.nit.APIRateLimiter.util.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/billing")
@Tag(name = "Billing", description = "Endpoints for managing subscription plans and invoices")
public class BillingController {

    private final BillingService billingService;
    private final JwtTokenProvider tokenProvider;

    public BillingController(BillingService billingService, JwtTokenProvider tokenProvider) {
        this.billingService = billingService;
        this.tokenProvider = tokenProvider;
    }

    @GetMapping("/plans")
    @Operation(summary = "List available plans and pricing")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getPlans() {
        return ResponseEntity.ok(ApiResponse.success(billingService.getPlans()));
    }

    @GetMapping("/status")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Get current billing status")
    public ResponseEntity<ApiResponse<BillingStatusResponse>> getStatus(HttpServletRequest request) {
        UUID userId = extractUserId(request);
        return ResponseEntity.ok(ApiResponse.success(billingService.getSubscription(userId)));
    }

    @PostMapping("/checkout-session")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Create Stripe checkout session for upgrading plan")
    public ResponseEntity<ApiResponse<Map<String, String>>> createCheckoutSession(
            HttpServletRequest request,
            @RequestParam String plan) {
        UUID userId = extractUserId(request);
        String url = billingService.createCheckoutSession(userId, plan);
        return ResponseEntity.ok(ApiResponse.success(Map.of("url", url)));
    }

    @PostMapping("/portal-session")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Create Stripe customer portal session")
    public ResponseEntity<ApiResponse<Map<String, String>>> createPortalSession(HttpServletRequest request) {
        UUID userId = extractUserId(request);
        String url = billingService.createPortalSession(userId);
        return ResponseEntity.ok(ApiResponse.success(Map.of("url", url)));
    }

    @GetMapping("/invoices")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "List billing history / invoices")
    public ResponseEntity<ApiResponse<List<InvoiceResponse>>> listInvoices(HttpServletRequest request) {
        UUID userId = extractUserId(request);
        return ResponseEntity.ok(ApiResponse.success(billingService.listInvoices(userId)));
    }

    @PostMapping("/webhook")
    @Operation(summary = "Stripe webhook receiver")
    public ResponseEntity<Void> stripeWebhook(
            @RequestBody String payload,
            @RequestHeader("Stripe-Signature") String sigHeader) {
        billingService.handleStripeWebhook(payload, sigHeader);
        return ResponseEntity.ok().build();
    }

    private UUID extractUserId(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            String jwt = bearerToken.substring(7);
            return tokenProvider.extractUserId(jwt);
        }
        throw new RuntimeException("User ID could not be extracted from token");
    }
}
