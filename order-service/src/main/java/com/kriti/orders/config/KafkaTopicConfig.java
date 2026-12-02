package com.kriti.orders.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

@Configuration
public class KafkaTopicConfig {

    /**
     * Topics this service produces, plus the payment topics it consumes (declared here too so they
     * always exist with 3 partitions) and the dead-letter topics for those consumers.
     */
    @Bean
    public KafkaAdmin.NewTopics orderTopics() {
        return new KafkaAdmin.NewTopics(
                topic("order.created"),
                topic("order.created.DLT"),
                topic("order.confirmed"),
                topic("order.cancelled"),
                topic("payment.completed"),
                topic("payment.failed"),
                topic("payment.completed.DLT"),
                topic("payment.failed.DLT"));
    }

    private org.apache.kafka.clients.admin.NewTopic topic(String name) {
        return TopicBuilder.name(name).partitions(3).replicas(1).build();
    }
}
