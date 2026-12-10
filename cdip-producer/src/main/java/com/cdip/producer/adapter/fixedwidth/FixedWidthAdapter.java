package com.cdip.producer.adapter.fixedwidth;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.cdip.common.event.CanonicalEvent;
import com.cdip.common.event.SourceFormat;
import com.cdip.producer.adapter.AdapterContext;
import com.cdip.producer.adapter.AdapterOutcome;
import com.cdip.producer.adapter.AdapterRejection;
import com.cdip.producer.adapter.Encodings;
import com.cdip.producer.adapter.FormatAdapter;
import com.cdip.producer.adapter.tabular.RowValues;
import com.cdip.producer.adapter.tabular.TabularRowMapper;

/**
 * STR-11/STR-12 (fixed-width): STR-12 is the universal encoding check ({@link Encodings}),
 * checked first here because a byte-position format is the one most sensitive to getting it
 * wrong; STR-11 is every data line's required {@code feed_field_mapping} columns present and
 * non-blank. {@code feed_field_mapping.source} is a {@code "start-end"} character range
 * (1-based, inclusive); line 1 is a human-readable label line and is always skipped.
 */
public final class FixedWidthAdapter implements FormatAdapter {

    @Override
    public SourceFormat format() {
        return SourceFormat.FIXED;
    }

    @Override
    public AdapterOutcome adapt(byte[] content, AdapterContext context) {
        if (!Encodings.isCleanlyDecodable(content, StandardCharsets.UTF_8)) {
            return new AdapterOutcome(List.of(), List.of(new AdapterRejection("STR-12", "file",
                    "File does not decode cleanly as UTF-8", "")));
        }

        String[] lines = new String(content, StandardCharsets.UTF_8).split("\r\n|\r|\n");
        List<CanonicalEvent> events = new ArrayList<>();
        List<AdapterRejection> rejections = new ArrayList<>();

        for (int i = 1; i < lines.length; i++) {
            String line = lines[i];
            if (line.isBlank()) {
                continue;
            }
            String recordRef = String.valueOf(i + 1);
            RowValues row = source -> extract(line, source);
            String trackingId = UUID.nameUUIDFromBytes(
                            (context.sourceFileId() + "|" + recordRef + "|" + line).getBytes(StandardCharsets.UTF_8))
                    .toString();

            TabularRowMapper.Result result = TabularRowMapper.map(context.fieldMappings(), row,
                    SourceFormat.FIXED, context, trackingId, recordRef, "STR-11");
            if (result.rejected()) {
                rejections.add(new AdapterRejection(result.rejectedRuleId(), recordRef, result.rejectedMessage(), line));
            } else {
                events.add(result.event());
            }
        }
        return new AdapterOutcome(List.copyOf(events), List.copyOf(rejections));
    }

    /** {@code rangeSpec} is {@code "start-end"}, 1-based and inclusive. */
    private static String extract(String line, String rangeSpec) {
        int dash = rangeSpec.indexOf('-');
        if (dash < 0) {
            return null;
        }
        try {
            int start = Integer.parseInt(rangeSpec.substring(0, dash).trim());
            int end = Integer.parseInt(rangeSpec.substring(dash + 1).trim());
            if (start < 1 || start > line.length()) {
                return null;
            }
            String value = line.substring(start - 1, Math.min(end, line.length())).trim();
            return value.isEmpty() ? null : value;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
