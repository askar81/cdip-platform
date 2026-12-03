package com.hl7parser.fileprocess.consumer.listener;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.stereotype.Component;

import com.hl7parser.fileprocess.common.Hl7KafkaHeaders;
import com.hl7parser.fileprocess.consumer.config.KafkaConsumerConfig;
import com.hl7parser.fileprocess.consumer.extract.Hl7ExtractionException;
import com.hl7parser.fileprocess.consumer.extract.Hl7MetadataExtractor;
import com.hl7parser.fileprocess.consumer.extract.Hl7PatientMetadata;
import com.hl7parser.fileprocess.consumer.extract.clinical.Hl7ClinicalMapper;
import com.hl7parser.fileprocess.consumer.persistence.Hl7StagingRecord;
import com.hl7parser.fileprocess.consumer.service.Hl7StagingService;

import ca.uhn.hl7v2.model.Message;

/**
 * Batch listener for {@code hl7-patient-events}. Each container thread receives up to
 * {@code max-poll-records} events, extracts identifiers plus the clinical detail (demographics, contacts,
 * visit, insurance, guarantor, diagnoses, procedures, charges, allergies, observations) from each, and
 * stages the whole batch in one transaction with JDBC batch inserts. Offsets are committed after this method returns (ack-mode BATCH).
 */
@Component
public class Hl7PatientEventListener {

    private static final Logger log = LoggerFactory.getLogger(Hl7PatientEventListener.class);
    private static final String MDC_TRACKING_ID = "trackingId";

    private final Hl7MetadataExtractor extractor;
    private final Hl7ClinicalMapper clinicalMapper;
    private final Hl7StagingService stagingService;
    private final DeadLetterPublishingRecoverer deadLetterRecoverer;

    public Hl7PatientEventListener(Hl7MetadataExtractor extractor,
                                   Hl7ClinicalMapper clinicalMapper,
                                   Hl7StagingService stagingService,
                                   DeadLetterPublishingRecoverer deadLetterRecoverer) {
        this.extractor = extractor;
        this.clinicalMapper = clinicalMapper;
        this.stagingService = stagingService;
        this.deadLetterRecoverer = deadLetterRecoverer;
    }

    @KafkaListener(id = "hl7-staging-listener",
                   topics = "${hl7.kafka.topic}",
                   containerFactory = KafkaConsumerConfig.BATCH_CONTAINER_FACTORY)
    public void onPatientEvents(List<ConsumerRecord<String, String>> records) {
        long startedNanos = System.nanoTime();
        Instant processedAt = Instant.now();
        List<Hl7StagingRecord> toStage = new ArrayList<>(records.size());
        int deadLettered = 0;

        for (ConsumerRecord<String, String> record : records) {
            String trackingId = resolveTrackingId(record);
            MDC.put(MDC_TRACKING_ID, trackingId);
            try {
                Message message = extractor.parse(record.value());
                Hl7PatientMetadata metadata = extractor.extract(message);
                Hl7StagingRecord staged = new Hl7StagingRecord(
                        trackingId,
                        metadata.mrn(),
                        metadata.patientName(),
                        metadata.dateOfBirth(),
                        metadata.eventType(),
                        metadata.triggerEvent(),
                        metadata.messageControlId(),
                        header(record, Hl7KafkaHeaders.SOURCE_FILE),
                        record.partition(),
                        record.offset(),
                        record.value(),
                        processedAt);
                staged.setSendingSystem(metadata.sendingApplication(), metadata.sendingFacility());
                staged.setClientCode(header(record, Hl7KafkaHeaders.CLIENT_CODE));
                clinicalMapper.populate(staged, message);
                toStage.add(staged);
                log.debug("Extracted {}^{} control ID {} from {}-{}@{}", metadata.eventType(),
                        metadata.triggerEvent(), metadata.messageControlId(),
                        record.topic(), record.partition(), record.offset());
            } catch (Hl7ExtractionException e) {
                log.error("Poison event at {}-{}@{} routed to dead-letter topic: {}",
                        record.topic(), record.partition(), record.offset(), e.getMessage());
                // Blocks until the DLT write is acknowledged; if that fails, the whole batch is retried.
                deadLetterRecoverer.accept(record, e);
                deadLettered++;
            } finally {
                MDC.remove(MDC_TRACKING_ID);
            }
        }

        int inserted = stagingService.stage(toStage);
        log.info("Processed batch of {} event(s): {} staged, {} duplicate(s) skipped, {} dead-lettered in {} ms",
                records.size(), inserted, toStage.size() - inserted, deadLettered,
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedNanos));
    }

    /**
     * Events from other publishers may lack the tracking header. The fallback is derived from the record's
     * coordinates, so redelivery of the same record still deduplicates.
     */
    private static String resolveTrackingId(ConsumerRecord<String, String> record) {
        String trackingId = header(record, Hl7KafkaHeaders.TRACKING_ID);
        if (trackingId != null) {
            return trackingId;
        }
        String coordinates = record.topic() + "-" + record.partition() + "@" + record.offset();
        String derived = UUID.nameUUIDFromBytes(coordinates.getBytes(StandardCharsets.UTF_8)).toString();
        log.warn("Event at {} has no {} header; using derived tracking ID {}",
                coordinates, Hl7KafkaHeaders.TRACKING_ID, derived);
        return derived;
    }

    private static String header(ConsumerRecord<String, String> record, String name) {
        Header header = record.headers().lastHeader(name);
        return header == null || header.value() == null ? null : new String(header.value(), StandardCharsets.UTF_8);
    }
}
