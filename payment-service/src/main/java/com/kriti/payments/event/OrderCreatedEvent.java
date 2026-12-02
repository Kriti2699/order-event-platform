package com.kriti.payments.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Consumed from topic order.created (contract owned by order-service). */
public record OrderCreatedEvent(
        UUID eventId,
        UUID orderId,
        String customerEmail,
        BigDecimal amount,
        Instant createdAt) {
}
