package com.kriti.orders.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Published to topic order.confirmed. */
public record OrderConfirmedEvent(
        UUID eventId,
        UUID orderId,
        String customerEmail,
        BigDecimal amount,
        Instant confirmedAt) {
}
