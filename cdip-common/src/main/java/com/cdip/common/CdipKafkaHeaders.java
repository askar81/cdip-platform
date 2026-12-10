package com.cdip.common;

/**
 * Kafka header names shared by the splitter/producer and the staging consumer.
 * Headers carry routing and lineage metadata so the payload can stay a pure HL7 string.
 */
public final class CdipKafkaHeaders {

    /** Deterministic per-patient-event UUID; the end-to-end traceability and idempotency key. */
    public static final String TRACKING_ID = "cdip-tracking-id";

    /** Name of the batch file the event was split from. */
    public static final String SOURCE_FILE = "cdip-source-file";

    /** MSH-10 of the published (possibly derived) message. */
    public static final String MESSAGE_CONTROL_ID = "cdip-message-control-id";

    /** MSH-9 message code and trigger, e.g. {@code ADT^A08}. */
    public static final String MESSAGE_TYPE = "cdip-message-type";

    /** "{messageSequence}.{patientSequence}" position of the event inside the source file. */
    public static final String SPLIT_SEQUENCE = "cdip-split-sequence";

    /**
     * RCM client code, when the file was dropped in a per-client inbound folder (e.g. incoming/DEMO). Downstream
     * it decides the client instead of the sending facility (MSH-4).
     */
    public static final String CLIENT_CODE = "cdip-client-code";

    private CdipKafkaHeaders() {
    }
}
