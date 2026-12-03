package com.hl7parser.fileprocess.consumer.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hl7parser.fileprocess.consumer.persistence.Hl7StagingRecord;
import com.hl7parser.fileprocess.consumer.persistence.Hl7StagingRecordRepository;

/**
 * Writes a poll batch to the staging table in one transaction.
 * <p>
 * Kafka delivers at least once, so each batch is first deduplicated by tracking ID: within the batch and
 * against rows already in the table. The check cannot race another consumer because tracking IDs are
 * deterministic and records with the same key always land on the same partition, which only one consumer
 * owns at a time. The unique constraint is the last line of defence.
 */
@Service
public class Hl7StagingService {

    private static final Logger log = LoggerFactory.getLogger(Hl7StagingService.class);

    private final Hl7StagingRecordRepository repository;

    public Hl7StagingService(Hl7StagingRecordRepository repository) {
        this.repository = repository;
    }

    /**
     * @return number of rows inserted
     */
    @Transactional
    public int stage(List<Hl7StagingRecord> candidates) {
        if (candidates.isEmpty()) {
            return 0;
        }

        Map<String, Hl7StagingRecord> byTrackingId = new LinkedHashMap<>();
        for (Hl7StagingRecord candidate : candidates) {
            byTrackingId.putIfAbsent(candidate.getTrackingId(), candidate);
        }

        Set<String> alreadyStaged = repository.findExistingTrackingIds(new ArrayList<>(byTrackingId.keySet()));
        List<Hl7StagingRecord> fresh = byTrackingId.values().stream()
                .filter(record -> !alreadyStaged.contains(record.getTrackingId()))
                .toList();

        repository.saveAll(fresh);

        int skipped = candidates.size() - fresh.size();
        if (skipped > 0) {
            log.debug("Skipped {} duplicate event(s) already staged or repeated within the batch", skipped);
        }
        return fresh.size();
    }
}
