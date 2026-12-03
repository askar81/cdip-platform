package com.hl7parser.fileprocess.producer.split;

/**
 * One isolated, single-patient HL7 message ready to publish.
 *
 * @param trackingId       deterministic UUID; identical on re-processing of the same file, which makes
 *                         downstream staging idempotent
 * @param sourceFile       batch file the message came from
 * @param messageSequence  1-based position of the originating MSH message in the file
 * @param patientSequence  1-based patient group within that message (1 when no split was needed)
 * @param messageControlId MSH-10 of this message (suffixed with -n for derived messages)
 * @param messageType      MSH-9.1^MSH-9.2, e.g. ADT^A08
 * @param mrn              resolved MRN, or null if PID-3 is empty
 * @param payload          ER7-encoded HL7 message with {@code \r} segment terminators
 */
public record Hl7PatientMessage(String trackingId,
                                String sourceFile,
                                int messageSequence,
                                int patientSequence,
                                String messageControlId,
                                String messageType,
                                String mrn,
                                String payload) {
}
