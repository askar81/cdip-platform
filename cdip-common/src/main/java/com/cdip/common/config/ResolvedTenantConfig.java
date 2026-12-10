package com.cdip.common.config;

/**
 * {@code tenant_config} for one {@code (tenantId, clientId)}, with every null column already
 * resolved: a client row's nulls fall back to the tenant default row ({@code clientId = "*"}),
 * and those nulls fall back to {@link TenantConfigDefaults}. {@code topicName},
 * {@code consumerGroup} and {@code kmsKeyId} fall back to {@code null} rather than a literal
 * default, since there is no sensible platform-wide value for them - callers use their own
 * static configuration when these are null.
 */
public record ResolvedTenantConfig(
        String tenantId,
        String clientId,
        String tier,
        String topicName,
        int partitions,
        String consumerGroup,
        int batchSize,
        int consumerThreads,
        int retryBudgetSeconds,
        int retryFirstWaitMs,
        int breakerCheckSeconds,
        int lateArrivalDays,
        String kmsKeyId) {

    public static ResolvedTenantConfig defaultsFor(String tenantId) {
        return new ResolvedTenantConfig(tenantId, "*", "shared", null,
                TenantConfigDefaults.PARTITIONS, null, TenantConfigDefaults.BATCH_SIZE,
                TenantConfigDefaults.PARTITIONS, TenantConfigDefaults.RETRY_BUDGET_SECONDS,
                TenantConfigDefaults.RETRY_FIRST_WAIT_MS, TenantConfigDefaults.BREAKER_CHECK_SECONDS,
                TenantConfigDefaults.LATE_ARRIVAL_DAYS, null);
    }
}
