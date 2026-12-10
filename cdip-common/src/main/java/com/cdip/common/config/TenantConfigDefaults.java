package com.cdip.common.config;

/**
 * Hard-coded fallback for every {@code tenant_config} column that has no sensible platform
 * default (section 8). Applied when neither a client row nor the tenant's {@code "*"} row sets
 * a value.
 */
public final class TenantConfigDefaults {

    public static final String TIER = "shared";
    public static final int PARTITIONS = 12;
    public static final int BATCH_SIZE = 500;
    /** "one thread per partition": consumerThreads defaults to {@link #PARTITIONS}. */
    public static final int CONSUMER_THREADS = PARTITIONS;
    public static final int RETRY_BUDGET_SECONDS = 30;
    public static final int RETRY_FIRST_WAIT_MS = 500;
    public static final int BREAKER_CHECK_SECONDS = 15;
    public static final int LATE_ARRIVAL_DAYS = 30;

    private TenantConfigDefaults() {
    }
}
