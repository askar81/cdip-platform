package com.hl7parser.fileprocess.common;

import ca.uhn.hl7v2.DefaultHapiContext;
import ca.uhn.hl7v2.HapiContext;
import ca.uhn.hl7v2.parser.CanonicalModelClassFactory;
import ca.uhn.hl7v2.validation.impl.ValidationContextFactory;

/**
 * Factory for the HAPI context used across the pipeline.
 * <p>
 * Every inbound version (2.3, 2.4, 2.5 ...) is parsed into the v2.5.1 structure classes via
 * {@link CanonicalModelClassFactory}, so Terser paths behave identically regardless of the
 * sender's MSH-12. Field-level validation is disabled: staging must accept real-world feeds,
 * while structural defects are still surfaced as {@code HL7Exception}s by the parser.
 * <p>
 * HAPI parsers are thread-safe once configured, so a single context per application is enough.
 */
public final class Hl7Contexts {

    public static final String CANONICAL_VERSION = "2.5.1";

    private Hl7Contexts() {
    }

    public static HapiContext newLenientContext() {
        HapiContext context = new DefaultHapiContext(new CanonicalModelClassFactory(CANONICAL_VERSION));
        context.setValidationContext(ValidationContextFactory.noValidation());
        return context;
    }
}
