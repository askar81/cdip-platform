package com.cdip.producer.validate;

import java.time.Clock;
import java.util.function.Function;
import java.util.function.Predicate;

import com.cdip.common.config.ResolvedTenantConfig;

/**
 * Everything a rule needs besides the event itself.
 *
 * @param tenantConfig        resolved tenant_config (batch/retry settings are not used here, but
 *                             {@code lateArrivalDays} is, by BUS-12)
 * @param expectedFacilityId  the facility feed_config registered this feed under, for BUS-01
 * @param knownEventType      REQ-02: is this eventType active in the catalog
 * @param severityOf          effective severity for a Layer 3/4 rule id (tenant override, else
 *                             {@link RuleCatalog}'s default) - never consulted for Layer 2 rules,
 *                             whose severity is fixed by design
 * @param referenceData       staged-state lookups and reference code tables
 * @param clock               for "24 h ahead", "age 0-120", "late arrival" checks
 */
public record ValidationContext(
        ResolvedTenantConfig tenantConfig,
        String expectedFacilityId,
        Predicate<String> knownEventType,
        Function<String, Severity> severityOf,
        ValidationReferenceData referenceData,
        Clock clock) {
}
