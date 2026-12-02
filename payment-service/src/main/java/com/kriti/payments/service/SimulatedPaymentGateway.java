package com.kriti.payments.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Fake gateway for demos: approves any amount up to app.payment.max-amount and
 * declines anything above it. Swap this class for a real provider integration.
 */
@Component
public class SimulatedPaymentGateway implements PaymentGateway {

    private final BigDecimal maxAmount;

    public SimulatedPaymentGateway(@Value("${app.payment.max-amount:50000}") BigDecimal maxAmount) {
        this.maxAmount = maxAmount;
    }

    @Override
    public GatewayResult charge(UUID orderId, BigDecimal amount) {
        if (amount.compareTo(maxAmount) > 0) {
            return GatewayResult.declined("Amount exceeds the payment limit of " + maxAmount.toPlainString());
        }
        return GatewayResult.ok();
    }
}
