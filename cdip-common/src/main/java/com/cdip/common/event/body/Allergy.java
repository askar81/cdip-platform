package com.cdip.common.event.body;

import java.time.LocalDate;
import java.util.List;

/** Allergy (HL7 AL1, FHIR AllergyIntolerance, C-CDA allergy concern act). */
public record Allergy(
        Integer setId,
        String allergenType,
        String allergenCode,
        String allergenText,
        String severity,
        List<String> reactions,
        LocalDate identifiedDate) {
}
