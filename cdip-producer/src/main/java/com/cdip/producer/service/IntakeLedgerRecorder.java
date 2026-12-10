package com.cdip.producer.service;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

import org.springframework.stereotype.Service;

import com.cdip.common.ledger.IntakeStage;
import com.cdip.common.ledger.LedgerOutcome;
import com.cdip.producer.persistence.IntakeLedgerEntry;
import com.cdip.producer.persistence.IntakeLedgerRepository;

/**
 * Records intake ledger activity (section 7): a no-PHI row in {@code intake_ledger} for every
 * record a stage drops or flags, and an in-memory passed counter per stage (passes vastly
 * outnumber drops, so they are not written as rows). {@code passed(stage) + dropped(stage) = }
 * the number of records that reached {@code stage}.
 * <p>
 * The passed counters reset on restart; they are a lightweight stand-in for a real metrics
 * pipeline (Micrometer/Grafana), which this build does not include since there is no dashboard
 * or HTTP layer in the project yet. {@code intake_ledger} itself is durable and is what a real
 * dashboard would query for drop/flag reasons by stage, tenant, facility and feed.
 */
@Service
public class IntakeLedgerRecorder {

    private final IntakeLedgerRepository repository;
    private final Map<IntakeStage, LongAdder> passedCounts = new ConcurrentHashMap<>();
    private final Map<IntakeStage, LongAdder> droppedCounts = new ConcurrentHashMap<>();
    private final Map<IntakeStage, LongAdder> flaggedCounts = new ConcurrentHashMap<>();

    public IntakeLedgerRecorder(IntakeLedgerRepository repository) {
        this.repository = repository;
    }

    public void recordPassed(IntakeStage stage) {
        passedCounts.computeIfAbsent(stage, s -> new LongAdder()).increment();
    }

    public void recordDropped(IntakeStage stage, String trackingId, String fileId, String reasonCode,
            String ruleId, String tenantId, String facilityId, String feedId) {
        droppedCounts.computeIfAbsent(stage, s -> new LongAdder()).increment();
        save(stage, LedgerOutcome.DROPPED, trackingId, fileId, reasonCode, ruleId, "REJECT", tenantId, facilityId, feedId);
    }

    public void recordFlagged(IntakeStage stage, String trackingId, String fileId, String reasonCode,
            String ruleId, String tenantId, String facilityId, String feedId) {
        flaggedCounts.computeIfAbsent(stage, s -> new LongAdder()).increment();
        save(stage, LedgerOutcome.FLAGGED, trackingId, fileId, reasonCode, ruleId, "WARN", tenantId, facilityId, feedId);
    }

    public long passed(IntakeStage stage) {
        return passedCounts.getOrDefault(stage, EMPTY).sum();
    }

    public long dropped(IntakeStage stage) {
        return droppedCounts.getOrDefault(stage, EMPTY).sum();
    }

    public long flagged(IntakeStage stage) {
        return flaggedCounts.getOrDefault(stage, EMPTY).sum();
    }

    private void save(IntakeStage stage, LedgerOutcome outcome, String trackingId, String fileId,
            String reasonCode, String ruleId, String severity, String tenantId, String facilityId, String feedId) {
        repository.save(IntakeLedgerEntry.builder()
                .stage(stage)
                .outcome(outcome)
                .trackingId(trackingId)
                .fileId(fileId)
                .reasonCode(reasonCode)
                .ruleId(ruleId)
                .severity(severity)
                .tenantId(tenantId)
                .facilityId(facilityId)
                .feedId(feedId)
                .at(Instant.now())
                .build());
    }

    private static final LongAdder EMPTY = new LongAdder();
}
