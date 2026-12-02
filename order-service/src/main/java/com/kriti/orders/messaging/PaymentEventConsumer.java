package com.kriti.orders.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kriti.orders.event.PaymentCompletedEvent;
import com.kriti.orders.event.PaymentFailedEvent;
import com.kriti.orders.service.OrderService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Receives payment results from payment-service and drives the order's status. */
@Component
public class PaymentEventConsumer {

    private final OrderService orderService;
    private final ObjectMapper objectMapper;

    public PaymentEventConsumer(OrderService orderService, ObjectMapper objectMapper) {
        this.orderService = orderService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "payment.completed")
    public void onPaymentCompleted(String payload) {
        PaymentCompletedEvent event = read(payload, PaymentCompletedEvent.class);
        if (event.eventId() == null || event.orderId() == null) {
            throw new IllegalArgumentException("payment.completed event is missing required fields");
        }
        orderService.handlePaymentCompleted(event);
    }

    @KafkaListener(topics = "payment.failed")
    public void onPaymentFailed(String payload) {
        PaymentFailedEvent event = read(payload, PaymentFailedEvent.class);
        if (event.eventId() == null || event.orderId() == null) {
            throw new IllegalArgumentException("payment.failed event is missing required fields");
        }
        orderService.handlePaymentFailed(event);
    }

    /** Malformed payload = permanent error: IllegalArgumentException is not retried, it goes to the DLT. */
    private <T> T read(String payload, Class<T> type) {
        try {
            return objectMapper.readValue(payload, type);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Malformed " + type.getSimpleName() + " payload", e);
        }
    }
}
