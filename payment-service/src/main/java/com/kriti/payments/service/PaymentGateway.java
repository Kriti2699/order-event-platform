package com.kriti.payments.service;

import java.math.BigDecimal;
import java.util.UUID;

/** Abstraction over the real payment provider (Razorpay, Stripe, ...). */
public interface PaymentGateway {

    GatewayResult charge(UUID orderId, BigDecimal amount);

    record GatewayResult(boolean success, String reason) {
        public static GatewayResult ok() { return new GatewayResult(true, null); }
        public static GatewayResult declined(String reason) { return new GatewayResult(false, reason); }
    }
}
