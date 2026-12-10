package com.cdip.common.event;

/** The six inbound formats CDIP accepts (section 1/2). Matches {@code feed_config.format}. */
public enum SourceFormat {
    HL7V2,
    FHIR,
    CCDA,
    CSV,
    XLSX,
    FIXED
}
