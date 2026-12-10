package com.cdip.common.event.body;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Billing charge (HL7 FT1, FHIR ChargeItem, charge-feed rows). {@code code}, {@code quantity},
 * {@code amount} and {@code serviceDate} are required by the schema (Layer 2 REQ rules for charges).
 */
public record Charge(
        Integer setId,
        String transactionId,
        String transactionType,
        Instant serviceDate,
        Instant postingDate,
        String transactionCode,
        String transactionDescription,
        String code,
        String description,
        String codeType,
        List<String> modifiers,
        BigDecimal quantity,
        BigDecimal amount,
        BigDecimal unitAmount,
        String departmentCode,
        List<String> diagnosisCodes,
        String performedBy,
        String orderedBy) {
}
