package com.cdip.producer.adapter.csv;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

import com.cdip.common.event.CanonicalEvent;
import com.cdip.common.event.SourceFormat;
import com.cdip.producer.adapter.AdapterContext;
import com.cdip.producer.adapter.AdapterOutcome;
import com.cdip.producer.adapter.AdapterRejection;
import com.cdip.producer.adapter.FormatAdapter;
import com.cdip.producer.adapter.tabular.RowValues;
import com.cdip.producer.adapter.tabular.TabularRowMapper;

/**
 * STR-09 (CSV): a header row plus every data row's {@code feed_field_mapping}-required columns
 * actually present and non-blank; mapping itself is entirely data-driven ({@code source} is the
 * CSV header name) rather than fixed code, since CSV carries no grammar of its own to validate.
 */
public final class CsvAdapter implements FormatAdapter {

    private static final CSVFormat FORMAT = CSVFormat.DEFAULT.builder()
            .setHeader()
            .setSkipHeaderRecord(true)
            .setIgnoreSurroundingSpaces(true)
            .setTrim(true)
            .build();

    @Override
    public SourceFormat format() {
        return SourceFormat.CSV;
    }

    @Override
    public AdapterOutcome adapt(byte[] content, AdapterContext context) {
        String text = new String(content, StandardCharsets.UTF_8);
        List<CanonicalEvent> events = new ArrayList<>();
        List<AdapterRejection> rejections = new ArrayList<>();

        try (CSVParser parser = CSVParser.parse(new StringReader(text), FORMAT)) {
            for (CSVRecord csvRecord : parser) {
                String recordRef = String.valueOf(csvRecord.getRecordNumber());
                RowValues row = source -> csvRecord.isMapped(source) && csvRecord.isSet(source)
                        ? emptyToNull(csvRecord.get(source)) : null;
                String trackingId = UUID.nameUUIDFromBytes(
                                (context.sourceFileId() + "|" + recordRef + "|" + csvRecord.toString())
                                        .getBytes(StandardCharsets.UTF_8))
                        .toString();

                TabularRowMapper.Result result = TabularRowMapper.map(context.fieldMappings(), row,
                        SourceFormat.CSV, context, trackingId, recordRef, "STR-09");
                if (result.rejected()) {
                    rejections.add(new AdapterRejection(result.rejectedRuleId(), recordRef,
                            result.rejectedMessage(), csvRecord.toString()));
                } else {
                    events.add(result.event());
                }
            }
        } catch (IOException | IllegalArgumentException | UncheckedIOException e) {
            return new AdapterOutcome(List.of(), List.of(new AdapterRejection("STR-09", "file",
                    "Content is not valid CSV (" + e.getClass().getSimpleName() + ")", truncate(text))));
        }
        return new AdapterOutcome(List.copyOf(events), List.copyOf(rejections));
    }

    private static String emptyToNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }

    private static String truncate(String content) {
        return content.length() <= 2000 ? content : content.substring(0, 2000);
    }
}
