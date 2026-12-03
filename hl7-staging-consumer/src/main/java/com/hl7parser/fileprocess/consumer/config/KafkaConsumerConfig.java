package com.hl7parser.fileprocess.consumer.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.kafka.ConcurrentKafkaListenerContainerFactoryConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.listener.RetryListener;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;

/**
 * Batch-mode concurrent listener container, plus error handling.
 * <p>
 * Failures are handled in two ways:
 * <ul>
 *   <li><b>Poison messages</b> (unparseable HL7, no MRN) are sent to the DLT one by one from inside the
 *       listener, so one bad record never blocks its partition.</li>
 *   <li><b>Transient failures</b> (database unavailable, lock timeouts) fail the whole batch. The
 *       {@link DefaultErrorHandler} re-seeks and retries with exponential back-off. If retries run out,
 *       every record of the batch goes to the DLT. Retries are safe because staging deduplicates by
 *       tracking ID.</li>
 * </ul>
 */
@Configuration(proxyBeanMethods = false)
public class KafkaConsumerConfig {

    private static final Logger log = LoggerFactory.getLogger(KafkaConsumerConfig.class);

    public static final String BATCH_CONTAINER_FACTORY = "hl7BatchListenerContainerFactory";

    @Bean(name = BATCH_CONTAINER_FACTORY)
    public ConcurrentKafkaListenerContainerFactory<Object, Object> hl7BatchListenerContainerFactory(
            ConcurrentKafkaListenerContainerFactoryConfigurer configurer,
            ConsumerFactory<Object, Object> consumerFactory,
            DefaultErrorHandler hl7ErrorHandler,
            Hl7ConsumerProperties properties) {

        ConcurrentKafkaListenerContainerFactory<Object, Object> factory = new ConcurrentKafkaListenerContainerFactory<>();
        // Applies spring.kafka.listener.* (ack-mode, poll-timeout, ...) from application.yml.
        configurer.configure(factory, consumerFactory);
        factory.setBatchListener(true);
        factory.setConcurrency(properties.concurrency());
        factory.setCommonErrorHandler(hl7ErrorHandler);
        return factory;
    }

    @Bean
    public DeadLetterPublishingRecoverer hl7DeadLetterRecoverer(KafkaTemplate<String, String> kafkaTemplate,
                                                                Hl7ConsumerProperties properties) {
        // Partition -1 lets the producer's partitioner choose, so the DLT may have fewer partitions than the source.
        return new DeadLetterPublishingRecoverer(kafkaTemplate,
                (record, ex) -> new TopicPartition(properties.deadLetterTopic(), -1));
    }

    @Bean
    public DefaultErrorHandler hl7ErrorHandler(DeadLetterPublishingRecoverer hl7DeadLetterRecoverer,
                                               Hl7ConsumerProperties properties) {
        Hl7ConsumerProperties.Retry retry = properties.retry();
        ExponentialBackOffWithMaxRetries backOff = new ExponentialBackOffWithMaxRetries(retry.maxRetries());
        backOff.setInitialInterval(retry.initialInterval().toMillis());
        backOff.setMultiplier(retry.multiplier());
        backOff.setMaxInterval(retry.maxInterval().toMillis());

        DefaultErrorHandler handler = new DefaultErrorHandler(hl7DeadLetterRecoverer, backOff);
        handler.setRetryListeners(new RetryListener() {
            @Override
            public void failedDelivery(ConsumerRecord<?, ?> record, Exception ex, int deliveryAttempt) {
                log.warn("Delivery attempt {} failed for {}-{}@{}: {}", deliveryAttempt,
                        record.topic(), record.partition(), record.offset(), ex.getMessage());
            }

            @Override
            public void failedDelivery(ConsumerRecords<?, ?> records, Exception ex, int deliveryAttempt) {
                log.warn("Delivery attempt {} failed for a batch of {} records: {}", deliveryAttempt,
                        records.count(), ex.getMessage());
            }
        });
        return handler;
    }

    /**
     * Declared here as well as in the producer. Otherwise a consumer that starts first subscribes, the broker
     * auto-creates the topic with 1 partition, and partitions added later go unnoticed until the next metadata
     * refresh (up to 5 minutes).
     */
    @Bean
    public NewTopic hl7PatientEventsTopic(Hl7ConsumerProperties properties) {
        return TopicBuilder.name(properties.topic()).partitions(properties.partitions()).replicas(1).build();
    }

    @Bean
    public NewTopic hl7DeadLetterTopic(Hl7ConsumerProperties properties) {
        return TopicBuilder.name(properties.deadLetterTopic()).partitions(3).replicas(1).build();
    }
}
