package com.kriti.orders.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Consumed from topic payment.completed (contract owned by payment-service). */
public record PaymentCompletedEvent(
        UUID eventId,
        UUID paymentId,
        UUID orderId,
        BigDecimal amount,
        Instant completedAt) {
}
