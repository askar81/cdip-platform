package com.cdip.producer.adapter.fhir;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import ca.uhn.fhir.context.FhirContext;
import ca.uhn.fhir.parser.DataFormatException;
import ca.uhn.fhir.parser.IParser;

import org.hl7.fhir.r4.model.Patient;
import org.hl7.fhir.r4.model.Resource;

import com.cdip.common.event.CanonicalEvent;
import com.cdip.common.event.SourceFormat;
import com.cdip.producer.adapter.AdapterContext;
import com.cdip.producer.adapter.AdapterOutcome;
import com.cdip.producer.adapter.AdapterRejection;
import com.cdip.producer.adapter.FormatAdapter;

/**
 * STR-05/06 (FHIR): STR-05 is valid FHIR JSON (anything {@link IParser} itself rejects); STR-06 is
 * a parsed resource/bundle that still has no {@code Patient} anywhere in it - every canonical
 * event needs one, so there is nothing to map. One file is one canonical event (see
 * {@link FhirCanonicalMapper}).
 */
public final class FhirAdapter implements FormatAdapter {

    /** HAPI's own guidance: one {@link FhirContext} per JVM, reused - building it is expensive. */
    private static final FhirContext FHIR_CONTEXT = FhirContext.forR4();

    private final FhirCanonicalMapper mapper = new FhirCanonicalMapper();

    @Override
    public SourceFormat format() {
        return SourceFormat.FHIR;
    }

    @Override
    public AdapterOutcome adapt(byte[] content, AdapterContext context) {
        String json = new String(content, StandardCharsets.UTF_8);
        IParser parser = FHIR_CONTEXT.newJsonParser();

        Resource resource;
        try {
            resource = (Resource) parser.parseResource(json);
        } catch (DataFormatException | ClassCastException e) {
            return new AdapterOutcome(List.of(), List.of(new AdapterRejection("STR-05", "1",
                    "Content is not valid FHIR JSON (" + e.getClass().getSimpleName() + ")", truncate(json))));
        }

        FhirResourceIndex index = FhirResourceIndex.of(resource);
        if (index.ofType(Patient.class).isEmpty()) {
            return new AdapterOutcome(List.of(), List.of(new AdapterRejection("STR-06", "1",
                    "No Patient resource found in the file", truncate(json))));
        }

        String trackingId = UUID.nameUUIDFromBytes((context.sourceFileId() + "|1|" + json).getBytes(StandardCharsets.UTF_8))
                .toString();
        CanonicalEvent event = mapper.map(resource, context, trackingId, "1");
        return new AdapterOutcome(List.of(event), List.of());
    }

    private static String truncate(String content) {
        return content.length() <= 2000 ? content : content.substring(0, 2000);
    }
}
