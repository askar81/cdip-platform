package com.cdip.producer.validate;

import java.util.List;
import java.util.Map;

/**
 * The full 48-rule catalogue (section 5), for reference and for default Layer 3/4 severities.
 * Layer 1 (STR-01..12) runs inside each format adapter, not here; Layer 2 (REQ) severity is
 * fixed per rule and does not consult this map. Only Layer 3 (FMT) and Layer 4 (BUS) are
 * "severity configurable per tenant" - {@link #DEFAULT_SEVERITY} is what applies absent a
 * {@code rule_severity_override} row.
 */
public final class RuleCatalog {

    public static final Map<String, Severity> DEFAULT_SEVERITY = Map.ofEntries(
            // Layer 3: formats and codes.
            Map.entry("FMT-01", Severity.REJECT), // ISO 8601 dates
            Map.entry("FMT-02", Severity.REJECT), // birth date range
            Map.entry("FMT-03", Severity.WARN),   // occurredAt <= 24h ahead
            Map.entry("FMT-04", Severity.WARN),   // sex in M/F/O/U
            Map.entry("FMT-05", Severity.REJECT), // MRN matches facility pattern
            Map.entry("FMT-06", Severity.REJECT), // SSN last-4 only / masked
            Map.entry("FMT-07", Severity.WARN),   // ZIP + USPS state
            Map.entry("FMT-08", Severity.WARN),   // 10-digit phone
            Map.entry("FMT-09", Severity.REJECT), // ICD-10-CM valid on service date
            Map.entry("FMT-10", Severity.REJECT), // CPT/HCPCS valid on service date
            Map.entry("FMT-11", Severity.REJECT), // LOINC valid on service date
            Map.entry("FMT-12", Severity.REJECT), // amounts: 2 decimals, USD

            // Layer 4: business rules.
            Map.entry("BUS-01", Severity.REJECT), // facility belongs to tenant
            Map.entry("BUS-02", Severity.REJECT), // dischargeAt after admitAt
            Map.entry("BUS-03", Severity.WARN),   // transfer/discharge names a staged visit (out of order)
            Map.entry("BUS-04", Severity.WARN),   // cancel names a staged event
            Map.entry("BUS-05", Severity.REJECT), // priorMrn differs from surviving MRN
            Map.entry("BUS-06", Severity.WARN),   // age 0-120
            Map.entry("BUS-07", Severity.WARN),   // charge amount > 0 unless credit
            Map.entry("BUS-08", Severity.WARN),   // charge date within visit
            Map.entry("BUS-09", Severity.WARN),   // charge diagnosis pointers resolve
            Map.entry("BUS-10", Severity.WARN),   // coverage start before expiry
            Map.entry("BUS-11", Severity.WARN),   // set IDs unique per list
            Map.entry("BUS-12", Severity.WARN));  // late arrival

    /** Rule id -> one-line description, for logs and documentation. */
    public static final Map<String, String> DESCRIPTIONS = buildDescriptions();

    private static Map<String, String> buildDescriptions() {
        return Map.ofEntries(
                Map.entry("REQ-01", "Tenant, facility and feed are registered"),
                Map.entry("REQ-02", "eventType is active in the event type catalog"),
                Map.entry("REQ-03", "occurredAt is present"),
                Map.entry("REQ-04", "MRN is present"),
                Map.entry("REQ-05", "Family name is present"),
                Map.entry("REQ-06", "Birth date is present"),
                Map.entry("REQ-07", "Sex is present"),
                Map.entry("REQ-08", "Visit number is present on encounter events"),
                Map.entry("REQ-09", "Class, location and admitAt are present on admits"),
                Map.entry("REQ-10", "dischargeAt is present on discharges"),
                Map.entry("REQ-11", "Prior MRN is present on merges"),
                Map.entry("REQ-12", "Each charge has code, quantity, amount and service date"),
                Map.entry("FMT-01", "Dates are ISO 8601 (feed time zone applied if absent)"),
                Map.entry("FMT-02", "Birth date is not in the future and not before 1900"),
                Map.entry("FMT-03", "occurredAt is at most 24h ahead of now"),
                Map.entry("FMT-04", "Sex is one of M/F/O/U"),
                Map.entry("FMT-05", "MRN matches the facility's pattern"),
                Map.entry("FMT-06", "SSN is kept as last 4 only; full SSN is masked"),
                Map.entry("FMT-07", "ZIP and USPS state are valid"),
                Map.entry("FMT-08", "Phone number is 10 digits"),
                Map.entry("FMT-09", "ICD-10-CM code is valid on the service date"),
                Map.entry("FMT-10", "CPT/HCPCS code is valid on the service date"),
                Map.entry("FMT-11", "LOINC code is valid on the service date"),
                Map.entry("FMT-12", "Amounts have 2 decimals and are in USD"),
                Map.entry("BUS-01", "Facility belongs to the tenant"),
                Map.entry("BUS-02", "dischargeAt is after admitAt"),
                Map.entry("BUS-03", "Transfer/discharge names a staged visit"),
                Map.entry("BUS-04", "Cancel names a staged event"),
                Map.entry("BUS-05", "Prior MRN differs from the surviving MRN"),
                Map.entry("BUS-06", "Age is between 0 and 120"),
                Map.entry("BUS-07", "Charge amount is above zero unless it is a credit"),
                Map.entry("BUS-08", "Charge service date falls within the visit"),
                Map.entry("BUS-09", "Charge diagnosis pointers resolve"),
                Map.entry("BUS-10", "Coverage effective date is before its expiration"),
                Map.entry("BUS-11", "Set IDs are unique within each repeating list"),
                Map.entry("BUS-12", "Event is older than the tenant's late_arrival_days"));
    }

    public static final List<String> LAYER_1_STRUCTURE_RULE_IDS = List.of(
            "STR-01", "STR-02", "STR-03", "STR-04", "STR-05", "STR-06",
            "STR-07", "STR-08", "STR-09", "STR-10", "STR-11", "STR-12");

    private RuleCatalog() {
    }
}
