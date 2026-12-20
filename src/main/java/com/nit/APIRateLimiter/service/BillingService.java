package com.nit.APIRateLimiter.service;

import com.nit.APIRateLimiter.dto.response.BillingStatusResponse;
import com.nit.APIRateLimiter.dto.response.InvoiceResponse;
import com.nit.APIRateLimiter.entity.Invoice;
import com.nit.APIRateLimiter.entity.User;
import com.nit.APIRateLimiter.enums.InvoiceStatus;
import com.nit.APIRateLimiter.enums.Plan;
import com.nit.APIRateLimiter.exception.ApiException;
import com.nit.APIRateLimiter.exception.ResourceNotFoundException;
import com.nit.APIRateLimiter.repository.InvoiceRepository;
import com.nit.APIRateLimiter.repository.UserRepository;
import com.nit.APIRateLimiter.util.HmacValidator;
import com.stripe.Stripe;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.Customer;
import com.stripe.model.Event;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import com.stripe.param.CustomerCreateParams;
import com.stripe.param.checkout.SessionCreateParams;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
public class BillingService {

    private final UserRepository userRepository;
    private final InvoiceRepository invoiceRepository;
    private final EmailService emailService;

    @Value("${stripe.webhook-secret}")
    private String webhookSecret;

    @Value("${stripe.pro-price-id}")
    private String proPriceId;

    @Value("${stripe.enterprise-price-id}")
    private String enterprisePriceId;

    @Value("${app.frontend-url}")
    private String frontendUrl;

    public BillingService(UserRepository userRepository, InvoiceRepository invoiceRepository, EmailService emailService) {
        this.userRepository = userRepository;
        this.invoiceRepository = invoiceRepository;
        this.emailService = emailService;
    }

    public List<Map<String, Object>> getPlans() {
        return List.of(
            Map.of("id", "FREE", "name", "Free", "price", 0),
            Map.of("id", "PRO", "name", "Pro", "price", 29),
            Map.of("id", "ENTERPRISE", "name", "Enterprise", "price", 199)
        );
    }

    public BillingStatusResponse getSubscription(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        
        return BillingStatusResponse.builder()
                .currentPlan(user.getPlan())
                .stripeSubscriptionId(user.getStripeSubscriptionId())
                .isPastDue(false) // You'd need to query Stripe API to verify actual status if needed
                .build();
    }

    @Transactional
    public String createCheckoutSession(UUID userId, String planStr) {
        User user = userRepository.findById(userId).orElseThrow();
        
        Plan plan;
        try {
            plan = Plan.valueOf(planStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ApiException("BAD_REQUEST", "Invalid plan type");
        }

        String priceId = plan == Plan.PRO ? proPriceId : enterprisePriceId;
        if (priceId == null || priceId.isEmpty()) {
            throw new ApiException("INTERNAL_ERROR", "Pricing configuration is missing");
        }

        // Dummy setup for testing
        if ("price_dummy".equals(priceId) || "sk_test_dummy".equals(Stripe.apiKey)) {
            user.setPlan(plan);
            user.setStripeSubscriptionId("sub_dummy_" + UUID.randomUUID().toString().substring(0,8));
            userRepository.save(user);
            return frontendUrl + "/dashboard";
        }

        try {
            String customerId = getOrCreateStripeCustomer(user);

            SessionCreateParams params = SessionCreateParams.builder()
                    .setMode(SessionCreateParams.Mode.SUBSCRIPTION)
                    .setCustomer(customerId)
                    .addLineItem(SessionCreateParams.LineItem.builder()
                            .setPrice(priceId)
                            .setQuantity(1L)
                            .build())
                    .setSuccessUrl(frontendUrl + "/dashboard/billing?success=true")
                    .setCancelUrl(frontendUrl + "/dashboard/billing?canceled=true")
                    .putMetadata("userId", userId.toString())
                    .putMetadata("plan", plan.name())
                    .build();

            Session session = Session.create(params);
            return session.getUrl();
        } catch (StripeException e) {
            log.error("Stripe Checkout error", e);
            throw new ApiException("STRIPE_ERROR", "Failed to create checkout session");
        }
    }

    @Transactional
    public String createPortalSession(UUID userId) {
        User user = userRepository.findById(userId).orElseThrow();
        
        if (user.getStripeCustomerId() == null && !"sk_test_dummy".equals(Stripe.apiKey)) {
            throw new ApiException("BAD_REQUEST", "User has no active billing profile");
        }

        // Dummy setup for testing
        if ("sk_test_dummy".equals(Stripe.apiKey) || (user.getStripeCustomerId() != null && user.getStripeCustomerId().startsWith("cus_dummy"))) {
            return frontendUrl + "/dashboard";
        }

        try {
            com.stripe.model.billingportal.Session portalSession = com.stripe.model.billingportal.Session.create(
                    com.stripe.param.billingportal.SessionCreateParams.builder()
                            .setCustomer(user.getStripeCustomerId())
                            .setReturnUrl(frontendUrl + "/dashboard/billing")
                            .build()
            );
            return portalSession.getUrl();
        } catch (StripeException e) {
            log.error("Stripe Portal error", e);
            throw new ApiException("STRIPE_ERROR", "Failed to create customer portal session");
        }
    }

    public List<InvoiceResponse> listInvoices(UUID userId) {
        return invoiceRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(inv -> InvoiceResponse.builder()
                        .id(inv.getId())
                        .stripeInvoiceId(inv.getStripeInvoiceId())
                        .amount(inv.getAmount())
                        .currency(inv.getCurrency())
                        .status(inv.getStatus())
                        .pdfUrl(inv.getPdfUrl())
                        .periodStart(inv.getPeriodStart())
                        .periodEnd(inv.getPeriodEnd())
                        .createdAt(inv.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    @Transactional
    public void handleStripeWebhook(String payload, String sigHeader) {
        try {
            Event event = Webhook.constructEvent(payload, sigHeader, webhookSecret);
            log.info("Received Stripe webhook event: {}", event.getType());

            switch (event.getType()) {
                case "checkout.session.completed": {
                    Session session = (Session) event.getDataObjectDeserializer().getObject().orElse(null);
                    if (session != null) {
                        String userIdStr = session.getMetadata().get("userId");
                        String planStr = session.getMetadata().get("plan");
                        if (userIdStr != null) {
                            User user = userRepository.findById(UUID.fromString(userIdStr)).orElse(null);
                            if (user != null) {
                                user.setPlan(Plan.valueOf(planStr));
                                user.setStripeSubscriptionId(session.getSubscription());
                                userRepository.save(user);
                            }
                        }
                    }
                    break;
                }
                case "customer.subscription.deleted": {
                    com.stripe.model.Subscription subscription = (com.stripe.model.Subscription) event.getDataObjectDeserializer().getObject().orElse(null);
                    if (subscription != null) {
                        User user = findUserByStripeCustomerId(subscription.getCustomer());
                        if (user != null) {
                            user.setPlan(Plan.FREE);
                            user.setStripeSubscriptionId(null);
                            userRepository.save(user);
                        }
                    }
                    break;
                }
                case "invoice.payment_succeeded": {
                    com.stripe.model.Invoice stripeInvoice = (com.stripe.model.Invoice) event.getDataObjectDeserializer().getObject().orElse(null);
                    if (stripeInvoice != null) {
                        User user = findUserByStripeCustomerId(stripeInvoice.getCustomer());
                        if (user != null) {
                            Invoice inv = Invoice.builder()
                                    .user(user)
                                    .stripeInvoiceId(stripeInvoice.getId())
                                    .amount(Math.toIntExact(stripeInvoice.getAmountPaid()))
                                    .currency(stripeInvoice.getCurrency())
                                    .status(InvoiceStatus.PAID)
                                    .pdfUrl(stripeInvoice.getInvoicePdf())
                                    .periodStart(LocalDateTime.ofInstant(Instant.ofEpochSecond(stripeInvoice.getPeriodStart()), ZoneId.systemDefault()))
                                    .periodEnd(LocalDateTime.ofInstant(Instant.ofEpochSecond(stripeInvoice.getPeriodEnd()), ZoneId.systemDefault()))
                                    .build();
                            invoiceRepository.save(inv);
                            emailService.sendInvoicePaid(user, inv);
                        }
                    }
                    break;
                }
                case "invoice.payment_failed": {
                    com.stripe.model.Invoice stripeInvoice = (com.stripe.model.Invoice) event.getDataObjectDeserializer().getObject().orElse(null);
                    if (stripeInvoice != null) {
                        User user = findUserByStripeCustomerId(stripeInvoice.getCustomer());
                        if (user != null) {
                            emailService.sendPaymentFailed(user);
                        }
                    }
                    break;
                }
            }
        } catch (SignatureVerificationException e) {
            log.error("Stripe webhook signature verification failed", e);
            throw new ApiException("BAD_REQUEST", "Invalid webhook signature");
        }
    }

    private User findUserByStripeCustomerId(String stripeCustomerId) {
        // In a real app, you might want to add findByStripeCustomerId to UserRepository
        // For simplicity, fetching all and filtering (not good for prod, but functional for now)
        return userRepository.findAll().stream()
                .filter(u -> stripeCustomerId.equals(u.getStripeCustomerId()))
                .findFirst()
                .orElse(null);
    }

    private String getOrCreateStripeCustomer(User user) throws StripeException {
        if (user.getStripeCustomerId() != null && !user.getStripeCustomerId().isEmpty()) {
            return user.getStripeCustomerId();
        }

        CustomerCreateParams params = CustomerCreateParams.builder()
                .setEmail(user.getEmail())
                .setName(user.getName())
                .putMetadata("userId", user.getId().toString())
                .build();

        Customer customer = Customer.create(params);
        user.setStripeCustomerId(customer.getId());
        userRepository.save(user);
        
        return customer.getId();
    }
}
