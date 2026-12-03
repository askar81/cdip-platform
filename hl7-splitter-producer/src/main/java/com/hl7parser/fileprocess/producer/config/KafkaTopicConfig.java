package com.hl7parser.fileprocess.producer.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Provisions the patient-events topic through Spring's KafkaAdmin on startup (no-op if it exists).
 * Producer tuning (acks, idempotence, batching, compression) lives in application.yml.
 */
@Configuration(proxyBeanMethods = false)
public class KafkaTopicConfig {

    @Bean
    public NewTopic hl7PatientEventsTopic(Hl7ProducerProperties properties) {
        Hl7ProducerProperties.Kafka kafka = properties.kafka();
        return TopicBuilder.name(kafka.topic())
                .partitions(kafka.partitions())
                .replicas(kafka.replicationFactor())
                .build();
    }
}
