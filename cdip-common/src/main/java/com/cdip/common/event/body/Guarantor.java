package com.cdip.common.event.body;

import java.time.LocalDate;

/** Financially responsible party (HL7 GT1, FHIR RelatedPerson/Account.guarantor). */
public record Guarantor(
        Integer setId,
        String guarantorNumber,
        String name,
        String guarantorType,
        String relationshipCode,
        String relationshipText,
        LocalDate dateOfBirth,
        String sex,
        String addressLine1,
        String city,
        String state,
        String postalCode,
        String homePhone,
        String businessPhone) {
}
