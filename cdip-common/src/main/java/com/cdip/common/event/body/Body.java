package com.cdip.common.event.body;

import java.util.List;

/**
 * The PHI-bearing body of a canonical event. This is the part that gets encrypted before
 * publishing (see {@code com.cdip.common.crypto}); the envelope around it stays in clear.
 */
public record Body(
        Patient patient,
        Encounter encounter,
        List<Contact> contacts,
        Guarantor guarantor,
        List<Coverage> coverages,
        List<Diagnosis> diagnoses,
        List<Procedure> procedures,
        List<Charge> charges,
        List<Allergy> allergies,
        List<Observation> observations) {

    public Body {
        contacts = contacts == null ? List.of() : List.copyOf(contacts);
        coverages = coverages == null ? List.of() : List.copyOf(coverages);
        diagnoses = diagnoses == null ? List.of() : List.copyOf(diagnoses);
        procedures = procedures == null ? List.of() : List.copyOf(procedures);
        charges = charges == null ? List.of() : List.copyOf(charges);
        allergies = allergies == null ? List.of() : List.copyOf(allergies);
        observations = observations == null ? List.of() : List.copyOf(observations);
    }
}
