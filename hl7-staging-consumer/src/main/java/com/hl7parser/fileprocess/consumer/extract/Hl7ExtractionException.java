package com.hl7parser.fileprocess.consumer.extract;

/**
 * The payload cannot be staged as-is (unparseable, or missing a mandatory identifier).
 * Retrying cannot help, so the record is routed straight to the dead-letter topic.
 */
public class Hl7ExtractionException extends RuntimeException {

    public Hl7ExtractionException(String message) {
        super(message);
    }

    public Hl7ExtractionException(String message, Throwable cause) {
        super(message, cause);
    }
}
