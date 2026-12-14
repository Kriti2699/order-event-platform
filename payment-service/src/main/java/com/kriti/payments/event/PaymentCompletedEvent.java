package com.kriti.payments.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Published to topic payment.completed. */
public record PaymentCompletedEvent(
        UUID eventId,
        UUID paymentId,
        UUID orderId,
        String customerEmail,
        BigDecimal amount,
        Instant completedAt) {
}
