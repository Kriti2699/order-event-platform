package com.kriti.payments.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kriti.payments.event.OrderCreatedEvent;
import com.kriti.payments.service.PaymentService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class OrderCreatedConsumer {

    private final PaymentService paymentService;
    private final ObjectMapper objectMapper;

    public OrderCreatedConsumer(PaymentService paymentService, ObjectMapper objectMapper) {
        this.paymentService = paymentService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "order.created")
    public void onOrderCreated(String payload) {
        OrderCreatedEvent event = parse(payload);
        paymentService.process(event);
    }

    /** A malformed payload is a permanent error: IllegalArgumentException is not retried, it goes to the DLT. */
    private OrderCreatedEvent parse(String payload) {
        try {
            OrderCreatedEvent event = objectMapper.readValue(payload, OrderCreatedEvent.class);
            if (event.eventId() == null || event.orderId() == null || event.amount() == null) {
                throw new IllegalArgumentException("order.created event is missing required fields");
            }
            return event;
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Malformed order.created payload", e);
        }
    }
}
