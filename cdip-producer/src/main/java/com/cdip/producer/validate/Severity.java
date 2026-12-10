package com.cdip.producer.validate;

/** A rule's effect on the record: reject it outright, or let it through flagged. */
public enum Severity {
    REJECT,
    WARN
}
