package com.cdip.common.event;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

/**
 * Shared Jackson configuration for {@link CanonicalEvent}, {@link CdipWireEvent} and their body
 * types: ISO-8601 instants/dates (never epoch millis), and unknown properties ignored so a
 * consumer running an older build of {@code cdip-common} does not fail on a field a newer
 * producer added.
 */
public final class CanonicalEventCodec {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    private CanonicalEventCodec() {
    }

    /** Returns the shared mapper. Jackson's {@code ObjectMapper} is thread-safe once configured. */
    public static ObjectMapper mapper() {
        return MAPPER;
    }
}
