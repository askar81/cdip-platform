package com.cdip.producer.service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.cdip.producer.persistence.RuleSeverityOverride;
import com.cdip.producer.persistence.RuleSeverityOverrideRepository;
import com.cdip.producer.validate.RuleCatalog;
import com.cdip.producer.validate.Severity;

import jakarta.annotation.PostConstruct;

/**
 * Caches {@code rule_severity_override} and resolves a Layer 3/4 rule id to its effective
 * severity: the tenant's override if one exists, else {@link RuleCatalog#DEFAULT_SEVERITY}.
 */
@Service
public class RuleSeverityCache {

    private static final Logger log = LoggerFactory.getLogger(RuleSeverityCache.class);

    private final RuleSeverityOverrideRepository repository;
    private final AtomicReference<Map<String, Map<String, Severity>>> cache = new AtomicReference<>(Map.of());

    public RuleSeverityCache(RuleSeverityOverrideRepository repository) {
        this.repository = repository;
    }

    @PostConstruct
    @Scheduled(fixedDelayString = "${cdip.rule-severity.refresh-interval:30s}")
    public void refresh() {
        try {
            List<RuleSeverityOverride> rows = repository.findAll();
            Map<String, Map<String, Severity>> byTenant = new ConcurrentHashMap<>();
            for (RuleSeverityOverride row : rows) {
                byTenant.computeIfAbsent(row.getId().getTenantId(), t -> new ConcurrentHashMap<>())
                        .put(row.getId().getRuleId(), Severity.valueOf(row.getSeverity()));
            }
            cache.set(byTenant);
            log.debug("Loaded {} rule_severity_override row(s)", rows.size());
        } catch (RuntimeException e) {
            log.warn("Could not refresh rule_severity_override; keeping the previous cache", e);
        }
    }

    public Severity resolve(String tenantId, String ruleId) {
        Severity override = cache.get().getOrDefault(tenantId, Map.of()).get(ruleId);
        if (override != null) {
            return override;
        }
        return RuleCatalog.DEFAULT_SEVERITY.getOrDefault(ruleId, Severity.WARN);
    }
}
