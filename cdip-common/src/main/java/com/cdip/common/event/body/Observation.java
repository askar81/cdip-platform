package com.cdip.common.event.body;

import java.time.Instant;

/** Result/observation (HL7 OBX, FHIR Observation/DiagnosticReport, C-CDA result observation). */
public record Observation(
        Integer setId,
        String valueType,
        String observationCode,
        String observationText,
        String codingSystem,
        String observationValue,
        String units,
        String referenceRange,
        String abnormalFlags,
        String resultStatus,
        Instant observedAt) {
}
