package com.cdip.consumer.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cdip.consumer.persistence.CdipStagingRecord;
import com.cdip.consumer.persistence.CdipStagingRecordRepository;

/**
 * Writes a poll batch to the staging table in one transaction.
 * <p>
 * Kafka delivers at least once, so each batch is first deduplicated by tracking ID: within the batch and
 * against rows already in the table. The check cannot race another consumer because tracking IDs are
 * deterministic and records with the same key always land on the same partition, which only one consumer
 * owns at a time. The unique constraint is the last line of defence.
 */
@Service
public class CdipStagingService {

    private static final Logger log = LoggerFactory.getLogger(CdipStagingService.class);

    private final CdipStagingRecordRepository repository;

    public CdipStagingService(CdipStagingRecordRepository repository) {
        this.repository = repository;
    }

    /**
     * @return number of rows inserted
     */
    @Transactional
    public int stage(List<CdipStagingRecord> candidates) {
        if (candidates.isEmpty()) {
            return 0;
        }

        Map<String, CdipStagingRecord> byTrackingId = new LinkedHashMap<>();
        for (CdipStagingRecord candidate : candidates) {
            byTrackingId.putIfAbsent(candidate.getTrackingId(), candidate);
        }

        Set<String> alreadyStaged = repository.findExistingTrackingIds(new ArrayList<>(byTrackingId.keySet()));
        List<CdipStagingRecord> fresh = byTrackingId.values().stream()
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
