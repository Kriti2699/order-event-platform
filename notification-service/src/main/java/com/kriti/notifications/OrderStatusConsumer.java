package com.kriti.notifications;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Listens for the order outcome published by order-service after payment. */
@Component
public class OrderStatusConsumer {

    private final NotificationService notificationService;

    public OrderStatusConsumer(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @KafkaListener(topics = "order.confirmed")
    public void onOrderConfirmed(String payload) {
        notificationService.processOrderConfirmed(payload);
    }

    @KafkaListener(topics = "order.cancelled")
    public void onOrderCancelled(String payload) {
        notificationService.processOrderCancelled(payload);
    }
}
