package com.cdip.producer.validate;

import java.util.List;

/**
 * @param violations every rule that fired, in evaluation order (REQ, then FMT, then BUS)
 * @param rejected   true if any violation has {@link Severity#REJECT}; the event must be dropped
 */
public record ValidationOutcome(List<RuleViolation> violations, boolean rejected) {

    public List<RuleViolation> warnings() {
        return violations.stream().filter(v -> v.severity() == Severity.WARN).toList();
    }
}
