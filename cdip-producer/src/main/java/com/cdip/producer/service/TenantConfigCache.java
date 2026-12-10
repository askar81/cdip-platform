package com.cdip.producer.service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.cdip.common.config.ResolvedTenantConfig;
import com.cdip.common.config.TenantConfigDefaults;
import com.cdip.producer.persistence.TenantConfig;
import com.cdip.producer.persistence.TenantConfigId;
import com.cdip.producer.persistence.TenantConfigRepository;

import jakarta.annotation.PostConstruct;

/**
 * Caches {@code tenant_config} and resolves {@code (tenantId, clientId)} to a fully-defaulted
 * {@link ResolvedTenantConfig} (section 8): a client row's nulls fall back to the tenant's
 * {@code "*"} row, and those fall back to {@link TenantConfigDefaults}. Batch size, thread count
 * and retry settings read from the cache apply on the next refresh, no restart needed.
 */
@Service
public class TenantConfigCache {

    private static final Logger log = LoggerFactory.getLogger(TenantConfigCache.class);

    private final TenantConfigRepository repository;
    private final AtomicReference<Map<String, Map<String, TenantConfig>>> cache =
            new AtomicReference<>(Map.of());

    public TenantConfigCache(TenantConfigRepository repository) {
        this.repository = repository;
    }

    @PostConstruct
    @Scheduled(fixedDelayString = "${cdip.tenant-config.refresh-interval:15s}")
    public void refresh() {
        try {
            List<TenantConfig> rows = repository.findAllByActiveTrue();
            Map<String, Map<String, TenantConfig>> byTenant = rows.stream()
                    .collect(Collectors.groupingBy(
                            row -> row.getId().getTenantId(),
                            Collectors.toMap(row -> row.getId().getClientId(), Function.identity())));
            cache.set(byTenant);
            log.debug("Loaded tenant_config for {} tenant(s)", byTenant.size());
        } catch (RuntimeException e) {
            log.warn("Could not refresh tenant_config; keeping the previous cache", e);
        }
    }

    public ResolvedTenantConfig resolve(String tenantId, String clientId) {
        Map<String, TenantConfig> tenantRows = cache.get().getOrDefault(tenantId, Map.of());
        TenantConfig clientRow = clientId == null ? null : tenantRows.get(clientId);
        TenantConfig defaultRow = tenantRows.get(TenantConfigId.DEFAULT_CLIENT_ID);

        return new ResolvedTenantConfig(
                tenantId,
                clientId == null ? TenantConfigId.DEFAULT_CLIENT_ID : clientId,
                firstNonNull(tierOf(clientRow), tierOf(defaultRow), TenantConfigDefaults.TIER),
                firstNonNull(topicOf(clientRow), topicOf(defaultRow), null),
                firstNonNull(clientRow == null ? null : clientRow.getPartitions(),
                        defaultRow == null ? null : defaultRow.getPartitions(), TenantConfigDefaults.PARTITIONS),
                firstNonNull(groupOf(clientRow), groupOf(defaultRow), null),
                firstNonNull(clientRow == null ? null : clientRow.getBatchSize(),
                        defaultRow == null ? null : defaultRow.getBatchSize(), TenantConfigDefaults.BATCH_SIZE),
                firstNonNull(clientRow == null ? null : clientRow.getConsumerThreads(),
                        defaultRow == null ? null : defaultRow.getConsumerThreads(), TenantConfigDefaults.CONSUMER_THREADS),
                firstNonNull(clientRow == null ? null : clientRow.getRetryBudgetSeconds(),
                        defaultRow == null ? null : defaultRow.getRetryBudgetSeconds(), TenantConfigDefaults.RETRY_BUDGET_SECONDS),
                firstNonNull(clientRow == null ? null : clientRow.getRetryFirstWaitMs(),
                        defaultRow == null ? null : defaultRow.getRetryFirstWaitMs(), TenantConfigDefaults.RETRY_FIRST_WAIT_MS),
                firstNonNull(clientRow == null ? null : clientRow.getBreakerCheckSeconds(),
                        defaultRow == null ? null : defaultRow.getBreakerCheckSeconds(), TenantConfigDefaults.BREAKER_CHECK_SECONDS),
                firstNonNull(clientRow == null ? null : clientRow.getLateArrivalDays(),
                        defaultRow == null ? null : defaultRow.getLateArrivalDays(), TenantConfigDefaults.LATE_ARRIVAL_DAYS),
                firstNonNull(kmsKeyOf(clientRow), kmsKeyOf(defaultRow), null));
    }

    private static String tierOf(TenantConfig row) {
        return row == null || row.getTier() == null ? null : row.getTier().name();
    }

    private static String topicOf(TenantConfig row) {
        return row == null ? null : row.getTopicName();
    }

    private static String groupOf(TenantConfig row) {
        return row == null ? null : row.getConsumerGroup();
    }

    private static String kmsKeyOf(TenantConfig row) {
        return row == null ? null : row.getKmsKeyId();
    }

    @SafeVarargs
    private static <T> T firstNonNull(T... candidates) {
        for (T candidate : candidates) {
            if (candidate != null) {
                return candidate;
            }
        }
        return null;
    }
}
