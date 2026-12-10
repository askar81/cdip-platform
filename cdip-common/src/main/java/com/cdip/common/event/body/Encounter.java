package com.cdip.common.event.body;

import java.time.Instant;

/** Canonical visit/encounter detail (HL7 PV1/PV2, FHIR Encounter, C-CDA encompassing encounter). */
public record Encounter(
        String visitNumber,
        String patientClass,
        String admissionType,
        String pointOfCare,
        String room,
        String bed,
        String facility,
        String hospitalService,
        String admitSource,
        String patientType,
        String financialClass,
        String attendingDoctorId,
        String attendingDoctorName,
        String referringDoctorId,
        String referringDoctorName,
        String admittingDoctorId,
        String admittingDoctorName,
        String dischargeDisposition,
        Instant admitAt,
        Instant dischargeAt,
        String admitReason) {
}
