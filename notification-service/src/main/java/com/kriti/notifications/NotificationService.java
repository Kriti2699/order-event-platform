package com.kriti.notifications;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notificationRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final EmailService emailService;
    private final ObjectMapper objectMapper;

    public NotificationService(NotificationRepository notificationRepository,
                               ProcessedEventRepository processedEventRepository,
                               EmailService emailService,
                               ObjectMapper objectMapper) {
        this.notificationRepository = notificationRepository;
        this.processedEventRepository = processedEventRepository;
        this.emailService = emailService;
        this.objectMapper = objectMapper;
    }

    /**
     * Each handler is idempotent: the "already processed?" marker and the business write happen in
     * the same transaction. Kafka delivers at-least-once, so the same event can arrive twice; the
     * second time we skip it.
     */
    @Transactional
    public void processOrderCreated(String payload) {
        OrderCreatedEvent e = parse(payload, OrderCreatedEvent.class);
        require(e.eventId(), e.orderId(), e.customerEmail());
        if (alreadyProcessed(e.eventId())) return;

        record(e.eventId(), e.orderId(), e.customerEmail(),
                "Order " + e.orderId() + " received. Amount: " + e.amount());
        emailService.sendOrderReceived(e.customerEmail(), e.orderId(), e.amount(), e.createdAt());
        log.info("Order-received email sent to {} for order {}", e.customerEmail(), e.orderId());
    }

    @Transactional
    public void processOrderConfirmed(String payload) {
        OrderConfirmedEvent e = parse(payload, OrderConfirmedEvent.class);
        require(e.eventId(), e.orderId(), e.customerEmail());
        if (alreadyProcessed(e.eventId())) return;

        record(e.eventId(), e.orderId(), e.customerEmail(),
                "Order " + e.orderId() + " confirmed. Payment received: " + e.amount());
        emailService.sendOrderConfirmed(e.customerEmail(), e.orderId(), e.amount(), e.confirmedAt());
        log.info("Order-confirmed email sent to {} for order {}", e.customerEmail(), e.orderId());
    }

    @Transactional
    public void processOrderCancelled(String payload) {
        OrderCancelledEvent e = parse(payload, OrderCancelledEvent.class);
        require(e.eventId(), e.orderId(), e.customerEmail());
        if (alreadyProcessed(e.eventId())) return;

        record(e.eventId(), e.orderId(), e.customerEmail(),
                "Order " + e.orderId() + " cancelled. Reason: " + e.reason());
        emailService.sendOrderCancelled(e.customerEmail(), e.orderId(), e.amount(), e.reason(), e.cancelledAt());
        log.info("Order-cancelled email sent to {} for order {}", e.customerEmail(), e.orderId());
    }

    private boolean alreadyProcessed(UUID eventId) {
        if (processedEventRepository.existsById(eventId)) {
            log.info("Duplicate event {} ignored", eventId);
            return true;
        }
        return false;
    }

    @Transactional
    public void processPaymentCompleted(String payload) {
        PaymentCompletedEvent e = parse(payload, PaymentCompletedEvent.class);
        require(e.eventId(), e.orderId(), e.paymentId(), e.customerEmail());
        if (alreadyProcessed(e.eventId())) return;

        record(e.eventId(), e.orderId(), e.customerEmail(),
                "Payment " + e.paymentId() + " successful for order " + e.orderId() + ". Amount: " + e.amount());
        emailService.sendPaymentSuccessful(e.customerEmail(), e.orderId(), e.paymentId(), e.amount(), e.completedAt());
        log.info("Payment-successful email sent to {} for order {}", e.customerEmail(), e.orderId());
    }

    private void record(UUID eventId, UUID orderId, String recipient, String message) {
        notificationRepository.save(new Notification(orderId, recipient, message));
        processedEventRepository.save(new ProcessedEvent(eventId));
    }

    private void require(Object... values) {
        for (Object v : values) {
            if (v == null) throw new IllegalArgumentException("Event is missing required fields");
        }
    }

    private <T> T parse(String payload, Class<T> type) {
        try {
            return objectMapper.readValue(payload, type);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Malformed " + type.getSimpleName() + " payload", e);
        }
    }
}
