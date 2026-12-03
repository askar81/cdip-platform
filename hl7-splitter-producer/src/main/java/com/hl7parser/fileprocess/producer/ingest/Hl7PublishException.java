package com.hl7parser.fileprocess.producer.ingest;

/**
 * Raised when Kafka did not acknowledge every message of a file within the publish timeout.
 */
public class Hl7PublishException extends RuntimeException {

    public Hl7PublishException(String message, Throwable cause) {
        super(message, cause);
    }
}
