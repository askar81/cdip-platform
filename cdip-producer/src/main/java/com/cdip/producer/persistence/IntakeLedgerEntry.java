package com.cdip.producer.persistence;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.cdip.common.ledger.IntakeStage;
import com.cdip.common.ledger.LedgerOutcome;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * One row per record dropped or flagged at a pipeline stage (section 7). No PHI: only ids, codes
 * and rule metadata. Ledger rows are infrequent relative to event volume, so a per-row identity
 * insert (no JDBC batching) is an acceptable trade for simplicity.
 */
@Entity
@Table(name = "intake_ledger")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntakeLedgerEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "tracking_id")
    private String trackingId;

    @Column(name = "file_id")
    private String fileId;

    @Enumerated(EnumType.STRING)
    @Column(name = "stage", nullable = false)
    private IntakeStage stage;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", nullable = false)
    private LedgerOutcome outcome;

    @Column(name = "reason_code")
    private String reasonCode;

    @Column(name = "rule_id")
    private String ruleId;

    @Column(name = "severity")
    private String severity;

    @Column(name = "tenant_id")
    private String tenantId;

    @Column(name = "facility_id")
    private String facilityId;

    @Column(name = "feed_id")
    private String feedId;

    @Column(name = "at", nullable = false)
    private Instant at;
}
