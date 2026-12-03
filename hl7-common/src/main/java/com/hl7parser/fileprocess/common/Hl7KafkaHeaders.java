package com.hl7parser.fileprocess.common;

/**
 * Kafka header names shared by the splitter/producer and the staging consumer.
 * Headers carry routing and lineage metadata so the payload can stay a pure HL7 string.
 */
public final class Hl7KafkaHeaders {

    /** Deterministic per-patient-event UUID; the end-to-end traceability and idempotency key. */
    public static final String TRACKING_ID = "hl7-tracking-id";

    /** Name of the batch file the event was split from. */
    public static final String SOURCE_FILE = "hl7-source-file";

    /** MSH-10 of the published (possibly derived) message. */
    public static final String MESSAGE_CONTROL_ID = "hl7-message-control-id";

    /** MSH-9 message code and trigger, e.g. {@code ADT^A08}. */
    public static final String MESSAGE_TYPE = "hl7-message-type";

    /** "{messageSequence}.{patientSequence}" position of the event inside the source file. */
    public static final String SPLIT_SEQUENCE = "hl7-split-sequence";

    /**
     * RCM client code, when the file was dropped in a per-client inbound folder (e.g. incoming/DEMO). Downstream
     * it decides the client instead of the sending facility (MSH-4).
     */
    public static final String CLIENT_CODE = "hl7-client-code";

    private Hl7KafkaHeaders() {
    }
}
