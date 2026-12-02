package com.kriti.notifications;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderCancelledEvent(
        UUID eventId,
        UUID orderId,
        String customerEmail,
        BigDecimal amount,
        String reason,
        Instant cancelledAt) {
}
