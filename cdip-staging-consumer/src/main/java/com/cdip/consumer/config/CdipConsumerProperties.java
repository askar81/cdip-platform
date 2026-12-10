package com.cdip.consumer.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Typed binding for the {@code cdip.*} block in application.yml.
 *
 * @param topic          topic carrying single-patient HL7 events
 * @param partitions     partition count to provision; must match the producer's cdip.kafka.partitions
 * @param deadLetterTopic destination for unparseable events and for batches that exhaust their retries
 * @param concurrency    listener threads per instance; values above the partition count leave threads idle
 * @param retry          back-off for transient failures such as the database being down
 */
@ConfigurationProperties(prefix = "cdip.kafka")
public record CdipConsumerProperties(String topic,
                                    int partitions,
                                    String deadLetterTopic,
                                    int concurrency,
                                    Retry retry) {

    public record Retry(Duration initialInterval, double multiplier, Duration maxInterval, int maxRetries) {
    }
}
