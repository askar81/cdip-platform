package com.hl7parser.fileprocess.consumer.service;

import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.hl7parser.fileprocess.consumer.extract.Hl7ExtractionException;
import com.hl7parser.fileprocess.consumer.extract.Hl7MetadataExtractor;
import com.hl7parser.fileprocess.consumer.extract.Hl7PatientMetadata;
import com.hl7parser.fileprocess.consumer.extract.clinical.Hl7ClinicalMapper;
import com.hl7parser.fileprocess.consumer.persistence.Hl7StagingRecord;
import com.hl7parser.fileprocess.consumer.persistence.Hl7StagingRecordRepository;

import ca.uhn.hl7v2.model.Message;

/**
 * Fills the clinical tables for records staged before clinical mapping existed, by re-parsing their stored
 * raw HL7. Runs once at startup, one transaction per chunk; a record that cannot be mapped is logged and
 * left as is.
 */
@Service
public class ClinicalDetailBackfill {

    private static final Logger log = LoggerFactory.getLogger(ClinicalDetailBackfill.class);
    private static final int CHUNK_SIZE = 200;

    private final Hl7StagingRecordRepository repository;
    private final Hl7MetadataExtractor extractor;
    private final Hl7ClinicalMapper clinicalMapper;
    private final TransactionTemplate transactions;

    public ClinicalDetailBackfill(Hl7StagingRecordRepository repository,
                                  Hl7MetadataExtractor extractor,
                                  Hl7ClinicalMapper clinicalMapper,
                                  TransactionTemplate transactions) {
        this.repository = repository;
        this.extractor = extractor;
        this.clinicalMapper = clinicalMapper;
        this.transactions = transactions;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void backfill() {
        List<UUID> ids = repository.findIdsWithoutClinicalDetail();
        if (ids.isEmpty()) {
            return;
        }
        log.info("Backfilling clinical detail for {} record(s) staged before clinical mapping", ids.size());
        int filled = 0;
        for (int from = 0; from < ids.size(); from += CHUNK_SIZE) {
            List<UUID> chunk = ids.subList(from, Math.min(from + CHUNK_SIZE, ids.size()));
            filled += transactions.execute(status -> backfillChunk(chunk));
        }
        log.info("Clinical detail backfill finished: {} filled, {} could not be mapped", filled, ids.size() - filled);
    }

    private int backfillChunk(List<UUID> ids) {
        int filled = 0;
        for (Hl7StagingRecord record : repository.findAllById(ids)) {
            try {
                Message message = extractor.parse(record.getRawHl7Content());
                Hl7PatientMetadata metadata = extractor.extract(message);
                record.setSendingSystem(metadata.sendingApplication(), metadata.sendingFacility());
                clinicalMapper.populate(record, message);
                filled++;
            } catch (Hl7ExtractionException e) {
                log.warn("Backfill skipped tracking ID {}: {}", record.getTrackingId(), e.getMessage());
            }
        }
        return filled;
    }
}
