package com.cdip.producer.adapter;

/**
 * Plain mirror of one {@code feed_field_mapping} row (section 3), for the data-driven adapters
 * (CSV, Excel, fixed-width). This package stays free of JPA, so the {@code ingest} layer converts
 * each {@code FeedFieldMapping} entity into one of these before calling the adapter.
 *
 * @param canonicalPath dotted path into the canonical event, e.g. {@code "patient.mrn"},
 *                       {@code "charges[].code"}; a repeating group always fills index 0
 * @param source        CSV: header name. Excel: column letter. Fixed-width: {@code "start-end"}
 *                      (1-based, inclusive)
 * @param transform     {@code trim | date:<pattern> | code-map:<name> | decimal:<scale>}, or null
 * @param defaultValue  used when the source cell/column is blank
 * @param required      if true and the resolved value is blank, the row is rejected (STR-09/10/11)
 * @param sortOrder     evaluation order; not currently load-bearing but kept for determinism
 */
public record FieldMapping(
        String canonicalPath,
        String source,
        String transform,
        String defaultValue,
        boolean required,
        int sortOrder) {
}
