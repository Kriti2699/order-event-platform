package com.kriti.notifications;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PaymentCompletedEvent(
        UUID eventId,
        UUID paymentId,
        UUID orderId,
        String customerEmail,
        BigDecimal amount,
        Instant completedAt) {
}