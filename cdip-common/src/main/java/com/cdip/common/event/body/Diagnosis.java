package com.cdip.common.event.body;

import java.time.Instant;

/** Diagnosis (HL7 DG1, FHIR Condition, C-CDA problem/encounter diagnosis). */
public record Diagnosis(
        Integer setId,
        String code,
        String description,
        String codingSystem,
        String diagnosisType,
        Integer priority,
        Instant diagnosedAt,
        String clinicianName) {
}
