package com.cdip.producer.validate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.cdip.common.event.CanonicalEvent;

/**
 * Runs Layers 2-4 (REQ, FMT, BUS) against one canonical event (section 5). Layer 1 (STR) already
 * ran inside the format adapter before this is reached.
 * <p>
 * A layer that produces any REJECT violation stops the pipeline there: running FMT rules against
 * an event that REQ already found to be missing its MRN (say) would be meaningless, and BUS rules
 * assume REQ/FMT already hold. A layer with only WARN violations lets the next layer run.
 */
public final class RuleEngine {

    public ValidationOutcome validate(CanonicalEvent event, ValidationContext context) {
        List<RuleViolation> violations = new ArrayList<>();

        if (!runLayer(ReqRules.ALL, event, context, violations)) {
            return new ValidationOutcome(List.copyOf(violations), true);
        }
        if (!runLayer(FmtRules.ALL, event, context, violations)) {
            return new ValidationOutcome(List.copyOf(violations), true);
        }
        boolean busOk = runLayer(BusRules.ALL, event, context, violations);
        return new ValidationOutcome(List.copyOf(violations), !busOk);
    }

    /** @return false if this layer produced a REJECT (caller should stop) */
    private boolean runLayer(List<ValidationRule> rules, CanonicalEvent event, ValidationContext context,
            List<RuleViolation> violations) {
        boolean rejected = false;
        for (ValidationRule rule : rules) {
            Optional<RuleViolation> violation = rule.evaluate(event, context);
            if (violation.isPresent()) {
                violations.add(violation.get());
                rejected |= violation.get().severity() == Severity.REJECT;
            }
        }
        return !rejected;
    }
}
