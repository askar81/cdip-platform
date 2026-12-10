package com.cdip.common.event.body;

/** Next of kin / emergency contact (HL7 NK1, FHIR Patient.contact, C-CDA participant). */
public record Contact(
        Integer setId,
        String name,
        String relationshipCode,
        String relationshipText,
        String contactRole,
        String addressLine1,
        String addressLine2,
        String city,
        String state,
        String postalCode,
        String country,
        String homePhone,
        String businessPhone,
        String email) {
}
