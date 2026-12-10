package com.cdip.producer.validate;

import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;

import com.cdip.common.event.CanonicalEvent;

/** Small factory methods so each rule in {@code ReqRules}/{@code FmtRules}/{@code BusRules} is one line. */
final class RuleSupport {

    private RuleSupport() {
    }

    /** Layer 2 (REQ): severity is fixed by design, not tenant-configurable. */
    static ValidationRule fixed(String id, Severity severity,
            BiPredicate<CanonicalEvent, ValidationContext> isValid,
            BiFunction<CanonicalEvent, ValidationContext, String> message) {
        return new ValidationRule() {
            @Override
            public String id() {
                return id;
            }

            @Override
            public Optional<RuleViolation> evaluate(CanonicalEvent event, ValidationContext context) {
                if (isValid.test(event, context)) {
                    return Optional.empty();
                }
                return Optional.of(new RuleViolation(id, severity, message.apply(event, context)));
            }
        };
    }

    /** Layer 3/4 (FMT/BUS): severity comes from {@code context.severityOf(id)} (tenant override, else {@link RuleCatalog}). */
    static ValidationRule configurable(String id,
            BiPredicate<CanonicalEvent, ValidationContext> isValid,
            BiFunction<CanonicalEvent, ValidationContext, String> message) {
        return new ValidationRule() {
            @Override
            public String id() {
                return id;
            }

            @Override
            public Optional<RuleViolation> evaluate(CanonicalEvent event, ValidationContext context) {
                if (isValid.test(event, context)) {
                    return Optional.empty();
                }
                Severity severity = context.severityOf().apply(id);
                return Optional.of(new RuleViolation(id, severity, message.apply(event, context)));
            }
        };
    }

    static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
