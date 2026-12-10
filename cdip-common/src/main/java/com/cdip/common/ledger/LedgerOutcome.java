package com.cdip.common.ledger;

/** What happened to a record at a stage. Only {@code DROPPED} and {@code FLAGGED} get a ledger row. */
public enum LedgerOutcome {
    /** Not written to the ledger as a row; counted as a metric instead. */
    PASSED,
    /** The record was rejected at this stage (a Layer 1/2 structure/required-field failure, a feed match failure, ...). */
    DROPPED,
    /** The record continued, but was marked for review (a Layer 3/4 warning, a possible duplicate, ...). */
    FLAGGED
}
