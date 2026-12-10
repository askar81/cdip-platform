package com.cdip.common.event;

import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Set;

import com.fasterxml.jackson.databind.JsonNode;
import com.networknt.schema.JsonSchema;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SchemaValidatorsConfig;
import com.networknt.schema.SpecVersion;
import com.networknt.schema.ValidationMessage;

/**
 * Validates a canonical event (as JSON) against {@code schema/cdip-canonical-event.schema.json}
 * on the classpath, the file also published to {@code docs/design/}. Used by adapters' layer-1
 * structure checks and by {@code CanonicalEventExampleTest} to keep the example event honest.
 */
public final class CanonicalEventSchema {

    private static final String SCHEMA_RESOURCE = "/schema/cdip-canonical-event.schema.json";
    private static final JsonSchema SCHEMA = loadSchema();

    private CanonicalEventSchema() {
    }

    public static Set<ValidationMessage> validate(JsonNode event) {
        return SCHEMA.validate(event);
    }

    public static Set<ValidationMessage> validate(String eventJson) {
        try {
            return validate(CanonicalEventCodec.mapper().readTree(eventJson));
        } catch (java.io.IOException e) {
            throw new UncheckedIOException("Event is not valid JSON", e);
        }
    }

    private static JsonSchema loadSchema() {
        JsonSchemaFactory factory = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012);
        SchemaValidatorsConfig config = SchemaValidatorsConfig.builder().build();
        try (InputStream in = CanonicalEventSchema.class.getResourceAsStream(SCHEMA_RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Missing classpath resource " + SCHEMA_RESOURCE);
            }
            return factory.getSchema(in, config);
        } catch (java.io.IOException e) {
            throw new UncheckedIOException("Failed to load " + SCHEMA_RESOURCE, e);
        }
    }
}
