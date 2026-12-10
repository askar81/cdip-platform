package com.cdip.producer.adapter.fixedwidth;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.cdip.common.event.CanonicalEvent;
import com.cdip.common.event.KnownEventTypes;
import com.cdip.producer.adapter.AdapterContext;
import com.cdip.producer.adapter.AdapterOutcome;
import com.cdip.producer.adapter.FieldMapping;

class FixedWidthAdapterTest {

    private final FixedWidthAdapter adapter = new FixedWidthAdapter();

    // Columns: MRN(1-10) LastName(11-25) FirstName(26-40) DOB(41-50) ChargeCode(51-55) Amount(56-65)
    private static final List<FieldMapping> MAPPINGS = List.of(
            new FieldMapping("patient.mrn", "1-10", "trim", null, true, 1),
            new FieldMapping("patient.familyName", "11-25", "trim", null, true, 2),
            new FieldMapping("patient.givenName", "26-40", "trim", null, false, 3),
            new FieldMapping("patient.dateOfBirth", "41-50", "date:MM/dd/yyyy", null, true, 4),
            new FieldMapping("charges[].code", "51-55", "trim", null, true, 5),
            new FieldMapping("charges[].amount", "56-65", "decimal:2", null, true, 6));

    private static AdapterContext context() {
        // event_type_mode = FIXED at the feed level: every row in this feed is a charge row.
        return new AdapterContext("tenant-1", "facility-1", "feed-fw", "1", "charges.txt",
                Instant.parse("2026-12-10T12:00:00Z"), KnownEventTypes.CHARGES_POSTED, MAPPINGS);
    }

    private static String line(String mrn, String lastName, String firstName, String dob, String code, String amount) {
        return pad(mrn, 10) + pad(lastName, 15) + pad(firstName, 15) + pad(dob, 10) + pad(code, 5) + pad(amount, 10);
    }

    private static String pad(String value, int width) {
        return String.format("%-" + width + "s", value).substring(0, width);
    }

    @Test
    void mapsADataLineIntoACanonicalEvent() {
        String header = pad("MRN", 10) + pad("LASTNAME", 15) + pad("FIRSTNAME", 15) + pad("DOB", 10)
                + pad("CODE", 5) + pad("AMOUNT", 10);
        String data = line("MRN100001", "Doe", "Jane", "05/12/1980", "99284", "850");
        String content = header + "\n" + data + "\n";

        AdapterOutcome outcome = adapter.adapt(content.getBytes(StandardCharsets.UTF_8), context());

        assertThat(outcome.rejections()).isEmpty();
        assertThat(outcome.events()).hasSize(1);
        CanonicalEvent event = outcome.events().get(0);

        assertThat(event.eventType()).isEqualTo(KnownEventTypes.CHARGES_POSTED);
        assertThat(event.body().patient().mrn()).isEqualTo("MRN100001");
        assertThat(event.body().patient().familyName()).isEqualTo("Doe");
        assertThat(event.body().patient().dateOfBirth()).isEqualTo(LocalDate.of(1980, 5, 12));
        assertThat(event.body().charges()).hasSize(1);
        assertThat(event.body().charges().get(0).code()).isEqualTo("99284");
        assertThat(event.body().charges().get(0).amount()).isEqualTo(new BigDecimal("850.00"));
        assertThat(event.source().feedId()).isEqualTo("feed-fw");
    }

    @Test
    void rejectsALineMissingARequiredColumn() {
        String header = pad("MRN", 10) + pad("LASTNAME", 15) + pad("FIRSTNAME", 15) + pad("DOB", 10)
                + pad("CODE", 5) + pad("AMOUNT", 10);
        String data = line("", "Doe", "Jane", "05/12/1980", "99284", "850");
        String content = header + "\n" + data + "\n";

        AdapterOutcome outcome = adapter.adapt(content.getBytes(StandardCharsets.UTF_8), context());

        assertThat(outcome.events()).isEmpty();
        assertThat(outcome.rejections()).hasSize(1);
        assertThat(outcome.rejections().get(0).ruleId()).isEqualTo("STR-11");
    }

    @Test
    void rejectsContentThatDoesNotDecodeCleanlyAsUtf8() {
        byte[] invalidUtf8 = new byte[] { (byte) 0xC3, (byte) 0x28 }; // invalid 2-byte UTF-8 sequence

        AdapterOutcome outcome = adapter.adapt(invalidUtf8, context());

        assertThat(outcome.events()).isEmpty();
        assertThat(outcome.rejections()).hasSize(1);
        assertThat(outcome.rejections().get(0).ruleId()).isEqualTo("STR-12");
    }
}
