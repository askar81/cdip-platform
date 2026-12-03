package com.hl7parser.fileprocess.producer.split;

/**
 * Counters for one batch file.
 *
 * @param messagesRead      MSH-delimited messages found in the file
 * @param patientEvents     single-patient messages emitted (can exceed messagesRead after patient splitting)
 * @param rejected          messages, patient groups or stray segments that were quarantined
 * @param batchCountMismatch true if any BTS-1 message count disagreed with the messages actually read
 */
public record SplitSummary(int messagesRead, int patientEvents, int rejected, boolean batchCountMismatch) {
}
