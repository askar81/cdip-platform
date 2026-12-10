package com.cdip.common.ledger;

/**
 * The seven stages the intake ledger tracks (section 7), named exactly as the design lists them
 * so ledger rows and dashboard queries read the same way the spec does. Every stage counts what
 * it passes (a metric, not a ledger row) and writes one ledger row per record it drops or flags,
 * so records in = passed + dropped at every stage.
 */
public enum IntakeStage {
    /** A file was claimed from inbound/. */
    Received,
    /** Feed lookup and content check (section 2). */
    FeedMatch,
    /** The format adapter split and mapped records to canonical events (section 3). */
    Parsed,
    /** The four validation layers ran (section 5). */
    Validated,
    /** The event was sent to Kafka and acknowledged (section 6). */
    Published,
    /** The Staging consumer read the event off Kafka. */
    Consumed,
    /** The event was written to the staging tables (section 10). */
    Staged
}
