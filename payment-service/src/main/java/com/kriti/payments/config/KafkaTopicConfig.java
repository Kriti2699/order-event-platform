package com.kriti.payments.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

@Configuration
public class KafkaTopicConfig {

    /** Topics this service produces, plus the dead-letter topic for the one it consumes. */
    @Bean
    public KafkaAdmin.NewTopics paymentTopics() {
        return new KafkaAdmin.NewTopics(
                TopicBuilder.name("payment.completed").partitions(3).replicas(1).build(),
                TopicBuilder.name("payment.failed").partitions(3).replicas(1).build(),
                TopicBuilder.name("order.created.DLT").partitions(3).replicas(1).build());
    }
}
