package com.cdip.producer.validate;

import java.util.Optional;

import com.cdip.common.event.CanonicalEvent;

/** One rule, identified by its id (e.g. {@code "REQ-04"}). See {@code RuleCatalog} for the full list. */
public interface ValidationRule {

    String id();

    /** Empty if the event satisfies this rule. */
    Optional<RuleViolation> evaluate(CanonicalEvent event, ValidationContext context);
}
