package com.hl7parser.fileprocess.producer.publish;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.concurrent.CompletableFuture;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.Headers;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import com.hl7parser.fileprocess.common.Hl7KafkaHeaders;
import com.hl7parser.fileprocess.producer.config.Hl7ProducerProperties;
import com.hl7parser.fileprocess.producer.split.Hl7PatientMessage;

/**
 * Publishes single-patient HL7 strings to Kafka.
 * <p>
 * The record key is a SHA-256 hash of the MRN: every event for one patient lands on the same partition
 * (so A08 updates and A40 merges are consumed in order) without putting the raw MRN in the key, which
 * brokers and tooling log far more freely than payloads. Events with no MRN are keyed by tracking ID.
 */
@Component
public class Hl7KafkaPublisher {

    private static final Logger log = LoggerFactory.getLogger(Hl7KafkaPublisher.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final String topic;

    public Hl7KafkaPublisher(KafkaTemplate<String, String> kafkaTemplate, Hl7ProducerProperties properties) {
        this.kafkaTemplate = kafkaTemplate;
        this.topic = properties.kafka().topic();
    }

    public CompletableFuture<SendResult<String, String>> publish(Hl7PatientMessage message) {
        return publish(message, null);
    }

    /** @param clientCode RCM client of the per-client inbound folder the file came from, or null */
    public CompletableFuture<SendResult<String, String>> publish(Hl7PatientMessage message, String clientCode) {
        ProducerRecord<String, String> record =
                new ProducerRecord<>(topic, partitionKey(message), message.payload());

        Headers headers = record.headers();
        addHeader(headers, Hl7KafkaHeaders.CLIENT_CODE, clientCode);
        addHeader(headers, Hl7KafkaHeaders.TRACKING_ID, message.trackingId());
        addHeader(headers, Hl7KafkaHeaders.SOURCE_FILE, message.sourceFile());
        addHeader(headers, Hl7KafkaHeaders.MESSAGE_CONTROL_ID, message.messageControlId());
        addHeader(headers, Hl7KafkaHeaders.MESSAGE_TYPE, message.messageType());
        addHeader(headers, Hl7KafkaHeaders.SPLIT_SEQUENCE,
                message.messageSequence() + "." + message.patientSequence());

        return kafkaTemplate.send(record).whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Failed to publish tracking ID {} ({} control ID {}) from {}",
                        message.trackingId(), message.messageType(), message.messageControlId(),
                        message.sourceFile(), ex);
            } else if (log.isDebugEnabled()) {
                log.debug("Published tracking ID {} to {}-{}@{}", message.trackingId(),
                        result.getRecordMetadata().topic(), result.getRecordMetadata().partition(),
                        result.getRecordMetadata().offset());
            }
        });
    }

    private static String partitionKey(Hl7PatientMessage message) {
        return message.mrn() == null ? message.trackingId() : sha256Hex(message.mrn());
    }

    private static void addHeader(Headers headers, String name, String value) {
        if (value != null) {
            headers.add(name, value.getBytes(StandardCharsets.UTF_8));
        }
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is mandated by the JDK spec", e);
        }
    }
}
