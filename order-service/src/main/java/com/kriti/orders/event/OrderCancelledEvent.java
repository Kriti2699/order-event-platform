package com.kriti.orders.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Published to topic order.cancelled. */
public record OrderCancelledEvent(
        UUID eventId,
        UUID orderId,
        String customerEmail,
        BigDecimal amount,
        String reason,
        Instant cancelledAt) {
}
