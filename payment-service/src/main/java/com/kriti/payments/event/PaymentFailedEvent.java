package com.kriti.payments.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Published to topic payment.failed. */
public record PaymentFailedEvent(
        UUID eventId,
        UUID paymentId,
        UUID orderId,
        BigDecimal amount,
        String reason,
        Instant failedAt) {
}
