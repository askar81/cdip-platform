package com.cdip.producer.ingest;

/**
 * Raised when Kafka did not acknowledge every message of a file within the publish timeout.
 */
public class CdipPublishException extends RuntimeException {

    public CdipPublishException(String message, Throwable cause) {
        super(message, cause);
    }
}
