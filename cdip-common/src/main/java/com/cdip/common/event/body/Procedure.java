package com.cdip.common.event.body;

import java.time.Instant;
import java.util.List;

/** Procedure (HL7 PR1, FHIR Procedure, C-CDA procedure activity). */
public record Procedure(
        Integer setId,
        String code,
        String description,
        String codingSystem,
        String codeType,
        List<String> modifiers,
        Instant performedAt,
        Integer minutes,
        String surgeonId,
        String surgeonName,
        String associatedDiagnosisCode,
        Integer priority) {
}
