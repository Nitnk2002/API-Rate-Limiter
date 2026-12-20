package com.nit.APIRateLimiter.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nit.APIRateLimiter.entity.Invoice;
import com.nit.APIRateLimiter.entity.Project;
import com.nit.APIRateLimiter.entity.User;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class EmailService {

    private final JavaMailSender mailSender;
    private final SpringTemplateEngine templateEngine;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    @Value("${app.from-email}")
    private String fromEmail;

    @Value("${app.frontend-url:http://localhost:3000}")
    private String frontendUrl;

    @Value("${RESEND_API_KEY:${MAIL_PASSWORD:}}")
    private String resendApiKey;

    public EmailService(JavaMailSender mailSender, SpringTemplateEngine templateEngine, ObjectMapper objectMapper) {
        this.mailSender = mailSender;
        this.templateEngine = templateEngine;
        this.objectMapper = objectMapper;
    }

    @Async
    public void sendWelcome(User user) {
        sendEmail(user.getEmail(), "Welcome to API Rate Limiter", "welcome", Map.of("name", user.getName()));
    }

    @Async
    public void sendQuotaWarning(User user, Project project, int percent) {
        sendEmail(user.getEmail(), "API Quota at " + percent + "% for " + project.getName(), "quota-warning",
            Map.of("name", user.getName(), "projectName", project.getName(), "percent", percent));
    }

    @Async
    public void sendRateLimitDigest(User user, Map<String, Object> stats) {
        sendEmail(user.getEmail(), "Daily Rate Limit Summary", "daily-digest",
            Map.of("name", user.getName(), "stats", stats));
    }

    @Async
    public void sendInvoicePaid(User user, Invoice invoice) {
        sendEmail(user.getEmail(), "Payment Confirmed - Thank You!", "invoice-paid",
            Map.of("name", user.getName(), "amount", invoice.getAmount() / 100.0, "currency", invoice.getCurrency().toUpperCase()));
    }

    @Async
    public void sendPaymentFailed(User user) {
        sendEmail(user.getEmail(), "Action Required: Payment Failed", "payment-failed",
            Map.of("name", user.getName()));
    }

    @Async
    public void sendApiKeyCreated(User user, String keyName) {
        sendEmail(user.getEmail(), "New API Key Created: " + keyName, "key-created",
            Map.of("name", user.getName(), "keyName", keyName));
    }

    @Async
    public void sendApiKeyRevoked(User user, String keyName) {
        sendEmail(user.getEmail(), "API Key Revoked: " + keyName, "key-revoked",
            Map.of("name", user.getName(), "keyName", keyName));
    }

    @Async
    public void sendPasswordReset(User user, String token) {
        String resetUrl = frontendUrl + "/reset-password?token=" + token;
        sendEmail(user.getEmail(), "Password Reset Request", "password-reset",
            Map.of("name", user.getName(), "resetUrl", resetUrl));
    }

    @Async
    public void sendOtpEmail(User user, String otp) {
        sendEmail(user.getEmail(), "Your Verification Code: " + otp, "otp-email",
            Map.of("name", user.getName(), "otp", otp));
    }

    private void sendEmail(String to, String subject, String templateName, Map<String, Object> variables) {
        try {
            Context context = new Context();
            context.setVariables(variables);
            context.setVariable("frontendUrl", frontendUrl);
            context.setVariable("dashboardUrl", frontendUrl + "/dashboard");
            String htmlBody = templateEngine.process(templateName, context);

            String cleanFrom = fromEmail == null ? "" : fromEmail.trim().replaceAll("^[\"']|[\"']$", "");
            String formattedFrom = cleanFrom.contains("<")
                    ? cleanFrom
                    : "API Rate Limiter <" + cleanFrom + ">";

            // Use Resend HTTPS API (port 443) so blocked outbound SMTP ports (587/465) never block email delivery
            if (resendApiKey != null && resendApiKey.startsWith("re_")) {
                String payload = objectMapper.writeValueAsString(Map.of(
                        "from", formattedFrom,
                        "to", List.of(to),
                        "subject", subject,
                        "html", htmlBody
                ));

                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create("https://api.resend.com/emails"))
                        .timeout(Duration.ofSeconds(15))
                        .header("Authorization", "Bearer " + resendApiKey)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(payload))
                        .build();

                HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                    log.info("Sent email via Resend HTTPS API to {} with subject: {}", to, subject);
                } else {
                    log.error("Resend API error ({}): {}", resp.statusCode(), resp.body());
                }
                return;
            }

            log.warn("RESEND_API_KEY / MAIL_PASSWORD is not a valid re_ key; skipping email to {}", to);
        } catch (Exception e) {
            log.error("Error sending email ({}): {}", templateName, e.getMessage(), e);
        }
    }
}
