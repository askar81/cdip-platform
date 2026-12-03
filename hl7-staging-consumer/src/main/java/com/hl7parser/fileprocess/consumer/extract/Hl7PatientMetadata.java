package com.hl7parser.fileprocess.consumer.extract;

import java.time.LocalDate;

/**
 * Key identifiers pulled from a single-patient HL7 message.
 *
 * @param mrn              PID-3 identifier typed MR (or the first identifier)
 * @param patientName      PID-5 formatted as "FAMILY, GIVEN MIDDLE"
 * @param dateOfBirth      PID-7 date part; null if absent or unparseable
 * @param eventType        MSH-9.1 message code, e.g. ADT
 * @param triggerEvent     MSH-9.2 trigger event (falls back to EVN-1), e.g. A08
 * @param messageControlId   MSH-10
 * @param sendingApplication MSH-3.1
 * @param sendingFacility    MSH-4.1; identifies the client the MRN belongs to
 */
public record Hl7PatientMetadata(String mrn,
                                 String patientName,
                                 LocalDate dateOfBirth,
                                 String eventType,
                                 String triggerEvent,
                                 String messageControlId,
                                 String sendingApplication,
                                 String sendingFacility) {
}
