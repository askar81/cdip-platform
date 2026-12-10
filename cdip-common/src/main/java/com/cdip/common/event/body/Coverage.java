package com.cdip.common.event.body;

import java.time.LocalDate;

/** Insurance coverage (HL7 IN1, FHIR Coverage, C-CDA coverage activity). */
public record Coverage(
        Integer setId,
        String planId,
        String planName,
        String planType,
        String companyId,
        String companyName,
        String companyAddressLine1,
        String companyCity,
        String companyState,
        String companyPostalCode,
        String companyPhone,
        String groupNumber,
        String groupName,
        String policyNumber,
        String memberId,
        String insuredName,
        String insuredRelationshipCode,
        String insuredRelationshipText,
        LocalDate insuredDateOfBirth,
        LocalDate effectiveDate,
        LocalDate expirationDate,
        Integer coordinationPriority) {
}
