package com.cdip.producer.persistence;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Per-tenant defaults ({@code client_id = "*"}) and per-client overrides (section 8). A null
 * column here means "fall back to the tenant default row, then to the hard-coded defaults" -
 * resolving that fallback is {@code TenantConfigResolver}'s job, not this entity's.
 */
@Entity
@Table(name = "tenant_config")
@Getter
@Setter
@NoArgsConstructor
public class TenantConfig {

    @EmbeddedId
    private TenantConfigId id;

    @Enumerated(EnumType.STRING)
    @Column(name = "tier", nullable = false)
    private Tier tier;

    @Column(name = "topic_name")
    private String topicName;

    @Column(name = "partitions")
    private Integer partitions;

    @Column(name = "consumer_group")
    private String consumerGroup;

    @Column(name = "batch_size")
    private Integer batchSize;

    @Column(name = "consumer_threads")
    private Integer consumerThreads;

    @Column(name = "retry_budget_s")
    private Integer retryBudgetSeconds;

    @Column(name = "retry_first_wait_ms")
    private Integer retryFirstWaitMs;

    @Column(name = "breaker_check_s")
    private Integer breakerCheckSeconds;

    @Column(name = "late_arrival_days")
    private Integer lateArrivalDays;

    @Column(name = "kms_key_id")
    private String kmsKeyId;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "updated_by")
    private String updatedBy;

    public enum Tier { shared, dedicated }
}
