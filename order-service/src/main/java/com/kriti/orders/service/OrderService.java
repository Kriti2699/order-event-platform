package com.kriti.orders.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kriti.orders.dto.CreateOrderRequest;
import com.kriti.orders.entity.Order;
import com.kriti.orders.entity.OrderStatus;
import com.kriti.orders.entity.OutboxEvent;
import com.kriti.orders.entity.ProcessedEvent;
import com.kriti.orders.event.OrderCancelledEvent;
import com.kriti.orders.event.OrderConfirmedEvent;
import com.kriti.orders.event.OrderCreatedEvent;
import com.kriti.orders.event.PaymentCompletedEvent;
import com.kriti.orders.event.PaymentFailedEvent;
import com.kriti.orders.repository.OrderRepository;
import com.kriti.orders.repository.OutboxEventRepository;
import com.kriti.orders.repository.ProcessedEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.UUID;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    public static final String TOPIC_CREATED = "order.created";
    public static final String TOPIC_CONFIRMED = "order.confirmed";
    public static final String TOPIC_CANCELLED = "order.cancelled";

    private final OrderRepository orderRepository;
    private final OutboxEventRepository outboxRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final ObjectMapper objectMapper;

    public OrderService(OrderRepository orderRepository,
                        OutboxEventRepository outboxRepository,
                        ProcessedEventRepository processedEventRepository,
                        ObjectMapper objectMapper) {
        this.orderRepository = orderRepository;
        this.outboxRepository = outboxRepository;
        this.processedEventRepository = processedEventRepository;
        this.objectMapper = objectMapper;
    }

    /**
     * Transactional outbox: the order and its event are written in ONE database
     * transaction, so we can never save an order without eventually publishing
     * its event (and never publish an event for an order that was rolled back).
     */
    @Transactional
    public Order createOrder(CreateOrderRequest request) {
        Order order = orderRepository.save(new Order(request.customerEmail(), request.amount()));

        UUID eventId = UUID.randomUUID();
        saveOutbox(eventId, order.getId(), TOPIC_CREATED,
                new OrderCreatedEvent(eventId, order.getId(), order.getCustomerEmail(),
                        order.getAmount(), order.getCreatedAt()));
        return order;
    }

    @Transactional(readOnly = true)
    public Order getOrder(UUID id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
    }

    /** payment.completed -> order becomes CONFIRMED and an order.confirmed event is published. */
    @Transactional
    public void handlePaymentCompleted(PaymentCompletedEvent event) {
        if (processedEventRepository.existsById(event.eventId())) {
            log.info("Duplicate payment.completed event {} ignored", event.eventId());
            return;
        }
        Order order = findForPaymentResult(event.orderId());
        processedEventRepository.save(new ProcessedEvent(event.eventId()));

        if (order.getStatus() != OrderStatus.CREATED) {
            log.info("Order {} is already {}, payment.completed ignored", order.getId(), order.getStatus());
            return;
        }
        order.confirm();

        UUID eventId = UUID.randomUUID();
        saveOutbox(eventId, order.getId(), TOPIC_CONFIRMED,
                new OrderConfirmedEvent(eventId, order.getId(), order.getCustomerEmail(),
                        order.getAmount(), Instant.now()));
        log.info("Order {} CONFIRMED", order.getId());
    }

    /** payment.failed -> order becomes CANCELLED (compensation) and an order.cancelled event is published. */
    @Transactional
    public void handlePaymentFailed(PaymentFailedEvent event) {
        if (processedEventRepository.existsById(event.eventId())) {
            log.info("Duplicate payment.failed event {} ignored", event.eventId());
            return;
        }
        Order order = findForPaymentResult(event.orderId());
        processedEventRepository.save(new ProcessedEvent(event.eventId()));

        if (order.getStatus() != OrderStatus.CREATED) {
            log.info("Order {} is already {}, payment.failed ignored", order.getId(), order.getStatus());
            return;
        }
        String reason = event.reason() == null ? "Payment failed" : event.reason();
        order.cancel(reason);

        UUID eventId = UUID.randomUUID();
        saveOutbox(eventId, order.getId(), TOPIC_CANCELLED,
                new OrderCancelledEvent(eventId, order.getId(), order.getCustomerEmail(),
                        order.getAmount(), reason, Instant.now()));
        log.info("Order {} CANCELLED: {}", order.getId(), reason);
    }

    private Order findForPaymentResult(UUID orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalStateException("Order not found for payment result: " + orderId));
    }

    private void saveOutbox(UUID eventId, UUID orderId, String topic, Object event) {
        try {
            outboxRepository.save(new OutboxEvent(eventId, orderId, topic, objectMapper.writeValueAsString(event)));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialize event", e);
        }
    }
}
