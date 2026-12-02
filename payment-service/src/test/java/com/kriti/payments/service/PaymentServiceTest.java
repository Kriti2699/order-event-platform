package com.kriti.payments.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.kriti.payments.entity.OutboxEvent;
import com.kriti.payments.entity.Payment;
import com.kriti.payments.entity.PaymentStatus;
import com.kriti.payments.event.OrderCreatedEvent;
import com.kriti.payments.repository.OutboxEventRepository;
import com.kriti.payments.repository.PaymentRepository;
import com.kriti.payments.repository.ProcessedEventRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PaymentServiceTest {

    private final PaymentRepository paymentRepository = mock(PaymentRepository.class);
    private final OutboxEventRepository outboxRepository = mock(OutboxEventRepository.class);
    private final ProcessedEventRepository processedRepository = mock(ProcessedEventRepository.class);
    private final PaymentGateway gateway = new SimulatedPaymentGateway(new BigDecimal("50000"));
    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
    private final PaymentService service =
            new PaymentService(paymentRepository, outboxRepository, processedRepository, gateway, mapper);

    private OrderCreatedEvent event(String amount) {
        return new OrderCreatedEvent(UUID.randomUUID(), UUID.randomUUID(), "a@b.com",
                new BigDecimal(amount), Instant.now());
    }

    @Test
    void process_smallAmount_savesSuccessAndPublishesPaymentCompleted() {
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        service.process(event("499.00"));

        ArgumentCaptor<Payment> payment = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository).save(payment.capture());
        assertEquals(PaymentStatus.SUCCESS, payment.getValue().getStatus());

        ArgumentCaptor<OutboxEvent> outbox = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepository).save(outbox.capture());
        assertEquals("payment.completed", outbox.getValue().getEventType());
    }

    @Test
    void process_amountAboveLimit_savesFailureAndPublishesPaymentFailed() {
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        service.process(event("75000.00"));

        ArgumentCaptor<Payment> payment = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository).save(payment.capture());
        assertEquals(PaymentStatus.FAILED, payment.getValue().getStatus());
        assertNotNull(payment.getValue().getFailureReason());

        ArgumentCaptor<OutboxEvent> outbox = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepository).save(outbox.capture());
        assertEquals("payment.failed", outbox.getValue().getEventType());
    }

    @Test
    void process_duplicateEvent_isIgnored() {
        OrderCreatedEvent e = event("499.00");
        when(processedRepository.existsById(e.eventId())).thenReturn(true);

        service.process(e);

        verify(paymentRepository, never()).save(any());
        verify(outboxRepository, never()).save(any());
    }

    @Test
    void process_orderAlreadyPaid_doesNotChargeTwice() {
        OrderCreatedEvent e = event("499.00");
        when(paymentRepository.findByOrderId(e.orderId()))
                .thenReturn(Optional.of(Payment.success(e.orderId(), e.amount())));

        service.process(e);

        verify(paymentRepository, never()).save(any());
        verify(outboxRepository, never()).save(any());
    }
}
