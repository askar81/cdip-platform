package com.cdip.common.ledger;

/**
 * Reason codes named explicitly in the design, for the stages that are not simple rule-ID
 * failures (those use the rule id itself, e.g. {@code "REQ-03"}, as the reason code).
 */
public final class ReasonCodes {

    // Feed match (section 2).
    public static final String FEED_UNKNOWN = "FEED_UNKNOWN";
    public static final String FEED_AMBIGUOUS = "FEED_AMBIGUOUS";
    public static final String FEED_INACTIVE = "FEED_INACTIVE";
    public static final String CONTENT_MISMATCH = "CONTENT_MISMATCH";

    // Dedup (section 7).
    public static final String REPLAY = "REPLAY";
    public static final String DUPLICATE_SOURCE = "DUPLICATE_SOURCE";
    public static final String POSSIBLE_DUPLICATE = "POSSIBLE_DUPLICATE";

    // Layer 4 business rules (section 5) that are about timing/ordering rather than one field.
    public static final String OUT_OF_ORDER = "OUT_OF_ORDER";
    public static final String LATE_ARRIVAL = "LATE_ARRIVAL";

    private ReasonCodes() {
    }
}
