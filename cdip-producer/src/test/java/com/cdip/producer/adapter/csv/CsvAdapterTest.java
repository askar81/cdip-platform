package com.cdip.producer.adapter.csv;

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

class CsvAdapterTest {

    private final CsvAdapter adapter = new CsvAdapter();

    private static final List<FieldMapping> MAPPINGS = List.of(
            new FieldMapping("eventType", "EventType", null, "ChargesPosted", true, 1),
            new FieldMapping("occurredAt", "ServiceDate", "date:MM/dd/yyyy", null, true, 2),
            new FieldMapping("patient.mrn", "MRN", "trim", null, true, 3),
            new FieldMapping("patient.familyName", "LastName", null, null, true, 4),
            new FieldMapping("patient.givenName", "FirstName", null, null, false, 5),
            new FieldMapping("patient.dateOfBirth", "DOB", "date:MM/dd/yyyy", null, true, 6),
            new FieldMapping("patient.sex", "Sex", "code-map:sex", null, false, 7),
            new FieldMapping("encounter.visitNumber", "VisitNumber", null, null, false, 8),
            new FieldMapping("charges[].code", "ChargeCode", null, null, true, 9),
            new FieldMapping("charges[].amount", "Amount", "decimal:2", null, true, 10),
            new FieldMapping("charges[].quantity", "Qty", null, "1", false, 11),
            new FieldMapping("charges[].serviceDate", "ServiceDate", "date:MM/dd/yyyy", null, false, 12));

    private static AdapterContext context() {
        return new AdapterContext("tenant-1", "facility-1", "feed-csv", "1", "charges.csv",
                Instant.parse("2026-12-10T12:00:00Z"), null, MAPPINGS);
    }

    @Test
    void mapsAChargeRowIntoACanonicalEvent() {
        String csv = "EventType,ServiceDate,MRN,LastName,FirstName,DOB,Sex,VisitNumber,ChargeCode,Amount,Qty\n"
                + ",12/10/2026,MRN100001,Doe,Jane,05/12/1980,2,V0001,99284,850,1\n";

        AdapterOutcome outcome = adapter.adapt(csv.getBytes(StandardCharsets.UTF_8), context());

        assertThat(outcome.rejections()).isEmpty();
        assertThat(outcome.events()).hasSize(1);
        CanonicalEvent event = outcome.events().get(0);

        assertThat(event.eventType()).isEqualTo(KnownEventTypes.CHARGES_POSTED);
        assertThat(event.occurredAt()).isEqualTo(Instant.parse("2026-12-10T00:00:00Z"));
        assertThat(event.body().patient().mrn()).isEqualTo("MRN100001");
        assertThat(event.body().patient().familyName()).isEqualTo("Doe");
        assertThat(event.body().patient().dateOfBirth()).isEqualTo(LocalDate.of(1980, 5, 12));
        assertThat(event.body().patient().sex()).isEqualTo("F");
        assertThat(event.body().encounter().visitNumber()).isEqualTo("V0001");
        assertThat(event.body().charges()).hasSize(1);
        assertThat(event.body().charges().get(0).code()).isEqualTo("99284");
        assertThat(event.body().charges().get(0).amount()).isEqualTo(new BigDecimal("850.00"));
        assertThat(event.body().charges().get(0).quantity()).isEqualTo(new BigDecimal("1"));
        assertThat(event.source().feedId()).isEqualTo("feed-csv");
    }

    @Test
    void rejectsARowMissingARequiredColumn() {
        String csv = "EventType,ServiceDate,MRN,LastName,FirstName,DOB,Sex,VisitNumber,ChargeCode,Amount,Qty\n"
                + ",12/10/2026,,Doe,Jane,05/12/1980,F,V0001,99284,850,1\n";

        AdapterOutcome outcome = adapter.adapt(csv.getBytes(StandardCharsets.UTF_8), context());

        assertThat(outcome.events()).isEmpty();
        assertThat(outcome.rejections()).hasSize(1);
        assertThat(outcome.rejections().get(0).ruleId()).isEqualTo("STR-09");
        assertThat(outcome.rejections().get(0).message()).contains("patient.mrn");
    }

    @Test
    void mapsMultipleRowsIndependently() {
        String csv = "EventType,ServiceDate,MRN,LastName,FirstName,DOB,Sex,VisitNumber,ChargeCode,Amount,Qty\n"
                + ",12/10/2026,MRN100001,Doe,Jane,05/12/1980,F,V0001,99284,850,1\n"
                + ",12/10/2026,MRN100002,Smith,John,01/01/1990,M,V0002,99285,920,2\n";

        AdapterOutcome outcome = adapter.adapt(csv.getBytes(StandardCharsets.UTF_8), context());

        assertThat(outcome.rejections()).isEmpty();
        assertThat(outcome.events()).extracting(e -> e.body().patient().mrn())
                .containsExactly("MRN100001", "MRN100002");
    }
}
