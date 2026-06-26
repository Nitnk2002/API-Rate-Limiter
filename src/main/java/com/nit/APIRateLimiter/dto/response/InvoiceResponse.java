package com.nit.APIRateLimiter.dto.response;

import com.nit.APIRateLimiter.enums.InvoiceStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceResponse {
    private UUID id;
    private String stripeInvoiceId;
    private Integer amount; // in cents
    private String currency;
    private InvoiceStatus status;
    private String pdfUrl;
    private LocalDateTime periodStart;
    private LocalDateTime periodEnd;
    private LocalDateTime createdAt;
}
