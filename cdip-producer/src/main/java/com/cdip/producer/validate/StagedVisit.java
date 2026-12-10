package com.cdip.producer.validate;

import java.time.Instant;

/** The slice of a staged {@code cdip_visit} row that Layer 4 rules need. */
public record StagedVisit(String visitNumber, Instant admitAt, Instant dischargeAt) {
}
