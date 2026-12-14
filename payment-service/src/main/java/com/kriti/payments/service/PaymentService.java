package com.kriti.payments.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kriti.payments.entity.OutboxEvent;
import com.kriti.payments.entity.Payment;
import com.kriti.payments.entity.ProcessedEvent;
import com.kriti.payments.event.OrderCreatedEvent;
import com.kriti.payments.event.PaymentCompletedEvent;
import com.kriti.payments.event.PaymentFailedEvent;
import com.kriti.payments.repository.OutboxEventRepository;
import com.kriti.payments.repository.PaymentRepository;
import com.kriti.payments.repository.ProcessedEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    public static final String TOPIC_COMPLETED = "payment.completed";
    public static final String TOPIC_FAILED = "payment.failed";

    private final PaymentRepository paymentRepository;
    private final OutboxEventRepository outboxRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final PaymentGateway gateway;
    private final ObjectMapper objectMapper;

    public PaymentService(PaymentRepository paymentRepository,
                          OutboxEventRepository outboxRepository,
                          ProcessedEventRepository processedEventRepository,
                          PaymentGateway gateway,
                          ObjectMapper objectMapper) {
        this.paymentRepository = paymentRepository;
        this.outboxRepository = outboxRepository;
        this.processedEventRepository = processedEventRepository;
        this.gateway = gateway;
        this.objectMapper = objectMapper;
    }

    /**
     * Handles an order.created event. In ONE transaction it: records the payment, writes the
     * result event to the outbox, and marks the incoming event as processed (idempotency).
     */
    @Transactional
    public void process(OrderCreatedEvent event) {
        if (processedEventRepository.existsById(event.eventId())) {
            log.info("Duplicate order.created event {} ignored", event.eventId());
            return;
        }
        if (paymentRepository.findByOrderId(event.orderId()).isPresent()) {
            log.info("Order {} already has a payment, ignoring", event.orderId());
            processedEventRepository.save(new ProcessedEvent(event.eventId()));
            return;
        }

        PaymentGateway.GatewayResult result = gateway.charge(event.orderId(), event.amount());

        if (result.success()) {
            Payment payment = paymentRepository.save(Payment.success(event.orderId(), event.amount()));
            UUID eventId = UUID.randomUUID();
            saveOutbox(eventId, event.orderId(), TOPIC_COMPLETED,
                    new PaymentCompletedEvent(eventId, payment.getId(), event.orderId(),
                            event.customerEmail(), event.amount(), Instant.now()));
            log.info("Payment SUCCESS for order {}", event.orderId());
        } else {
            Payment payment = paymentRepository.save(
                    Payment.failed(event.orderId(), event.amount(), result.reason()));
            UUID eventId = UUID.randomUUID();
            saveOutbox(eventId, event.orderId(), TOPIC_FAILED,
                    new PaymentFailedEvent(eventId, payment.getId(), event.orderId(),
                            event.amount(), result.reason(), Instant.now()));
            log.info("Payment FAILED for order {}: {}", event.orderId(), result.reason());
        }

        processedEventRepository.save(new ProcessedEvent(event.eventId()));
    }

    @Transactional(readOnly = true)
    public java.util.Optional<Payment> findByOrderId(UUID orderId) {
        return paymentRepository.findByOrderId(orderId);
    }

    private void saveOutbox(UUID eventId, UUID orderId, String topic, Object event) {
        try {
            outboxRepository.save(new OutboxEvent(eventId, orderId, topic, objectMapper.writeValueAsString(event)));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialize event", e);
        }
    }
}
