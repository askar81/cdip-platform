package com.cdip.producer.validate;

/**
 * One rule's failure against one event. {@code ruleId} and {@code severity} are what the intake
 * ledger records (section 7); {@code message} is for logs only and must never contain PHI.
 */
public record RuleViolation(String ruleId, Severity severity, String message) {
}
