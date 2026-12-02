package com.kriti.payments.dto;

import com.kriti.payments.entity.Payment;
import com.kriti.payments.entity.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentResponse(UUID id, UUID orderId, BigDecimal amount, PaymentStatus status,
                              String failureReason, Instant createdAt) {

    public static PaymentResponse from(Payment p) {
        return new PaymentResponse(p.getId(), p.getOrderId(), p.getAmount(), p.getStatus(),
                p.getFailureReason(), p.getCreatedAt());
    }
}
