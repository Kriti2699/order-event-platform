package com.kriti.orders.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Consumed from topic payment.failed (contract owned by payment-service). */
public record PaymentFailedEvent(
        UUID eventId,
        UUID paymentId,
        UUID orderId,
        BigDecimal amount,
        String reason,
        Instant failedAt) {
}
