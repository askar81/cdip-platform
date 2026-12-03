package com.hl7parser.fileprocess.producer.split;

/**
 * HL7 content that could not be turned into a publishable message.
 *
 * @param sourceFile      batch file the content came from
 * @param messageSequence 1-based MSH message position, or 0 for segments outside any message
 * @param lineNumber      line in the source file where the rejected content starts
 * @param reason          human-readable cause; must never contain PHI
 * @param rawContent      the rejected segments, kept for quarantine and replay
 */
public record RejectedHl7Message(String sourceFile,
                                 int messageSequence,
                                 int lineNumber,
                                 String reason,
                                 String rawContent) {
}
