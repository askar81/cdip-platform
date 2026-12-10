package com.cdip.common.event;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.networknt.schema.ValidationMessage;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Keeps {@code cdip-canonical-event.example.json} honest against the schema it is meant to
 * demonstrate, and checks the example round-trips through the Java model without losing fields.
 */
class CanonicalEventExampleTest {

    private static final String EXAMPLE_RESOURCE = "/schema/cdip-canonical-event.example.json";

    @Test
    void exampleEventValidatesAgainstTheSchema() throws IOException {
        JsonNode exampleNode;
        try (InputStream in = getClass().getResourceAsStream(EXAMPLE_RESOURCE)) {
            assertThat(in).as("classpath resource " + EXAMPLE_RESOURCE).isNotNull();
            exampleNode = CanonicalEventCodec.mapper().readTree(in);
        }

        Set<ValidationMessage> errors = CanonicalEventSchema.validate(exampleNode);
        assertThat(errors).as("schema validation errors: %s", errors).isEmpty();
    }

    @Test
    void exampleEventRoundTripsThroughTheJavaModel() throws IOException {
        String json = readExample();
        CanonicalEvent event = CanonicalEventCodec.mapper().readValue(json, CanonicalEvent.class);

        assertThat(event.schemaVersion()).isEqualTo("1.0");
        assertThat(event.eventType()).isEqualTo("PatientAdmitted");
        assertThat(event.source().format()).isEqualTo("HL7V2");
        assertThat(event.body().patient().mrn()).isEqualTo("MRN200001");
        assertThat(event.body().charges()).hasSize(1);
        assertThat(event.body().charges().get(0).code()).isEqualTo("99284");

        String reserialized = CanonicalEventCodec.mapper().writeValueAsString(event);
        Set<ValidationMessage> errors = CanonicalEventSchema.validate(reserialized);
        assertThat(errors).as("schema validation errors after round-trip: %s", errors).isEmpty();
    }

    private static String readExample() throws IOException {
        try (InputStream in = CanonicalEventExampleTest.class.getResourceAsStream(EXAMPLE_RESOURCE)) {
            if (in == null) {
                throw new UncheckedIOException(new IOException("Missing " + EXAMPLE_RESOURCE));
            }
            return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
    }
}
