package com.kriti.notifications;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

@Configuration
public class KafkaTopicConfig {

    /** Dead-letter topics for the order.confirmed / order.cancelled listeners (order.created.DLT already exists). */
    @Bean
    public KafkaAdmin.NewTopics notificationTopics() {
        return new KafkaAdmin.NewTopics(
                TopicBuilder.name("order.confirmed.DLT").partitions(3).replicas(1).build(),
                TopicBuilder.name("order.cancelled.DLT").partitions(3).replicas(1).build());
    }
}
