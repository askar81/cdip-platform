package com.cdip.producer.adapter.tabular;

import java.util.List;

import com.cdip.common.event.CanonicalEvent;
import com.cdip.common.event.SourceFormat;
import com.cdip.producer.adapter.AdapterContext;
import com.cdip.producer.adapter.FieldMapping;

/**
 * Shared mapping logic for every data-driven adapter (CSV, Excel, fixed-width): resolve each
 * {@code feed_field_mapping} row against one row's values, apply its transform, and either build
 * the canonical event or reject the row for a blank required field - the one Layer 1 (STR) check
 * this phase enforces for data-driven feeds, since there is no fixed segment grammar to validate
 * against the way HL7/FHIR/C-CDA have.
 */
public final class TabularRowMapper {

    private TabularRowMapper() {
    }

    public static Result map(List<FieldMapping> mappings, RowValues row, SourceFormat format,
            AdapterContext context, String trackingId, String recordRef, String missingRequiredRuleId) {
        CanonicalRowBuilder builder = new CanonicalRowBuilder();
        for (FieldMapping mapping : mappings) {
            String raw = row.get(mapping.source());
            String resolved = (raw == null || raw.isBlank()) ? mapping.defaultValue() : raw;
            if (resolved == null || resolved.isBlank()) {
                if (mapping.required()) {
                    return Result.rejected(missingRequiredRuleId, "Required field '" + mapping.canonicalPath()
                            + "' (source '" + mapping.source() + "') is blank");
                }
                continue;
            }
            builder.set(mapping.canonicalPath(), Transforms.apply(mapping.transform(), resolved));
        }
        return Result.mapped(builder.build(format, context, trackingId, recordRef));
    }

    public record Result(CanonicalEvent event, String rejectedRuleId, String rejectedMessage) {

        static Result mapped(CanonicalEvent event) {
            return new Result(event, null, null);
        }

        static Result rejected(String ruleId, String message) {
            return new Result(null, ruleId, message);
        }

        public boolean rejected() {
            return event == null;
        }
    }
}
