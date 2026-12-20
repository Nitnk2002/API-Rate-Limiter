package com.nit.APIRateLimiter.service;

import com.nit.APIRateLimiter.entity.Invoice;
import com.nit.APIRateLimiter.entity.Project;
import com.nit.APIRateLimiter.entity.User;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

import java.util.Map;

@Slf4j
@Service
public class EmailService {

    private final JavaMailSender mailSender;
    private final SpringTemplateEngine templateEngine;

    @Value("${app.from-email}")
    private String fromEmail;

    public EmailService(JavaMailSender mailSender, SpringTemplateEngine templateEngine) {
        this.mailSender = mailSender;
        this.templateEngine = templateEngine;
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
        // Assume frontend URL is http://localhost:3000 for local dev
        String resetUrl = "http://localhost:3000/reset-password?token=" + token;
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
            String htmlBody = templateEngine.process(templateName, context);

            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            
            helper.setFrom(fromEmail);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(htmlBody, true);

            mailSender.send(message);
            log.info("Sent email to {} with subject: {}", to, subject);
        } catch (MessagingException e) {
            log.error("Failed to send email to {}", to, e);
        } catch (Exception e) {
            log.error("Error processing email template: {}", templateName, e);
        }
    }
}
