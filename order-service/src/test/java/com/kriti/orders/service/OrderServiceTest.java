package com.kriti.orders.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.kriti.orders.dto.CreateOrderRequest;
import com.kriti.orders.entity.Order;
import com.kriti.orders.entity.OrderStatus;
import com.kriti.orders.entity.OutboxEvent;
import com.kriti.orders.event.PaymentCompletedEvent;
import com.kriti.orders.event.PaymentFailedEvent;
import com.kriti.orders.repository.OrderRepository;
import com.kriti.orders.repository.OutboxEventRepository;
import com.kriti.orders.repository.ProcessedEventRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class OrderServiceTest {

    private final OrderRepository orderRepository = mock(OrderRepository.class);
    private final OutboxEventRepository outboxRepository = mock(OutboxEventRepository.class);
    private final ProcessedEventRepository processedRepository = mock(ProcessedEventRepository.class);
    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
    private final OrderService service =
            new OrderService(orderRepository, outboxRepository, processedRepository, mapper);

    private Order newOrder() {
        return new Order("a@b.com", new BigDecimal("499.00"));
    }

    @Test
    void createOrder_savesOrderAndOutboxEventTogether() {
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        Order order = service.createOrder(new CreateOrderRequest("a@b.com", new BigDecimal("499.00")));

        assertEquals(OrderStatus.CREATED, order.getStatus());

        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepository).save(captor.capture());
        assertEquals(order.getId(), captor.getValue().getAggregateId());
        assertEquals("order.created", captor.getValue().getEventType());
        assertFalse(captor.getValue().isPublished());
        assertTrue(captor.getValue().getPayload().contains("a@b.com"));
    }

    @Test
    void paymentCompleted_confirmsOrderAndWritesOrderConfirmedEvent() {
        Order order = newOrder();
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));

        service.handlePaymentCompleted(new PaymentCompletedEvent(
                UUID.randomUUID(), UUID.randomUUID(), order.getId(), order.getAmount(), Instant.now()));

        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepository).save(captor.capture());
        assertEquals("order.confirmed", captor.getValue().getEventType());
    }

    @Test
    void paymentFailed_cancelsOrderWithReasonAndWritesOrderCancelledEvent() {
        Order order = newOrder();
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));

        service.handlePaymentFailed(new PaymentFailedEvent(
                UUID.randomUUID(), UUID.randomUUID(), order.getId(), order.getAmount(),
                "Card declined", Instant.now()));

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals("Card declined", order.getCancelReason());
        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepository).save(captor.capture());
        assertEquals("order.cancelled", captor.getValue().getEventType());
    }

    @Test
    void duplicatePaymentEvent_isIgnored() {
        UUID eventId = UUID.randomUUID();
        when(processedRepository.existsById(eventId)).thenReturn(true);

        service.handlePaymentCompleted(new PaymentCompletedEvent(
                eventId, UUID.randomUUID(), UUID.randomUUID(), new BigDecimal("10"), Instant.now()));

        verifyNoInteractions(orderRepository);
        verify(outboxRepository, never()).save(any());
    }

    @Test
    void paymentCompleted_forAlreadyCancelledOrder_changesNothing() {
        Order order = newOrder();
        order.cancel("Payment failed");
        when(orderRepository.findById(order.getId())).thenReturn(Optional.of(order));

        service.handlePaymentCompleted(new PaymentCompletedEvent(
                UUID.randomUUID(), UUID.randomUUID(), order.getId(), order.getAmount(), Instant.now()));

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        verify(outboxRepository, never()).save(any());
    }
}
