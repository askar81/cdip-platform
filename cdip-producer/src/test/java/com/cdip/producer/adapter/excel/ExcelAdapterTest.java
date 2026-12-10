package com.cdip.producer.adapter.excel;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import com.cdip.common.event.CanonicalEvent;
import com.cdip.common.event.KnownEventTypes;
import com.cdip.producer.adapter.AdapterContext;
import com.cdip.producer.adapter.AdapterOutcome;
import com.cdip.producer.adapter.FieldMapping;

class ExcelAdapterTest {

    private final ExcelAdapter adapter = new ExcelAdapter();

    private static final String[] HEADER = { "EventType", "ServiceDate", "MRN", "LastName", "FirstName", "DOB",
            "Sex", "VisitNumber", "ChargeCode", "Amount", "Qty" };

    private static final List<FieldMapping> MAPPINGS = List.of(
            new FieldMapping("eventType", "A", null, "ChargesPosted", true, 1),
            new FieldMapping("occurredAt", "B", "date:MM/dd/yyyy", null, true, 2),
            new FieldMapping("patient.mrn", "C", "trim", null, true, 3),
            new FieldMapping("patient.familyName", "D", null, null, true, 4),
            new FieldMapping("patient.givenName", "E", null, null, false, 5),
            new FieldMapping("patient.dateOfBirth", "F", "date:MM/dd/yyyy", null, true, 6),
            new FieldMapping("patient.sex", "G", null, null, false, 7),
            new FieldMapping("encounter.visitNumber", "H", null, null, false, 8),
            new FieldMapping("charges[].code", "I", null, null, true, 9),
            new FieldMapping("charges[].amount", "J", "decimal:2", null, true, 10),
            new FieldMapping("charges[].quantity", "K", null, "1", false, 11));

    private static AdapterContext context() {
        return new AdapterContext("tenant-1", "facility-1", "feed-xlsx", "1", "charges.xlsx",
                Instant.parse("2026-12-10T12:00:00Z"), null, MAPPINGS);
    }

    private static byte[] workbook(String[]... rows) {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Charges");
            writeRow(sheet, 0, HEADER);
            for (int i = 0; i < rows.length; i++) {
                writeRow(sheet, i + 1, rows[i]);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void writeRow(Sheet sheet, int rowIndex, String[] values) {
        Row row = sheet.createRow(rowIndex);
        for (int i = 0; i < values.length; i++) {
            row.createCell(i).setCellValue(values[i]);
        }
    }

    @Test
    void mapsAChargeRowIntoACanonicalEvent() {
        byte[] bytes = workbook(new String[] { "", "12/10/2026", "MRN100001", "Doe", "Jane", "05/12/1980", "F",
                "V0001", "99284", "850", "1" });

        AdapterOutcome outcome = adapter.adapt(bytes, context());

        assertThat(outcome.rejections()).isEmpty();
        assertThat(outcome.events()).hasSize(1);
        CanonicalEvent event = outcome.events().get(0);

        assertThat(event.eventType()).isEqualTo(KnownEventTypes.CHARGES_POSTED);
        assertThat(event.occurredAt()).isEqualTo(Instant.parse("2026-12-10T00:00:00Z"));
        assertThat(event.body().patient().mrn()).isEqualTo("MRN100001");
        assertThat(event.body().patient().dateOfBirth()).isEqualTo(LocalDate.of(1980, 5, 12));
        assertThat(event.body().encounter().visitNumber()).isEqualTo("V0001");
        assertThat(event.body().charges()).hasSize(1);
        assertThat(event.body().charges().get(0).amount()).isEqualTo(new BigDecimal("850.00"));
        assertThat(event.source().feedId()).isEqualTo("feed-xlsx");
    }

    @Test
    void rejectsARowMissingARequiredColumn() {
        byte[] bytes = workbook(new String[] { "", "12/10/2026", "", "Doe", "Jane", "05/12/1980", "F",
                "V0001", "99284", "850", "1" });

        AdapterOutcome outcome = adapter.adapt(bytes, context());

        assertThat(outcome.events()).isEmpty();
        assertThat(outcome.rejections()).hasSize(1);
        assertThat(outcome.rejections().get(0).ruleId()).isEqualTo("STR-10");
    }

    @Test
    void skipsBlankTrailingRows() {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Charges");
            writeRow(sheet, 0, HEADER);
            writeRow(sheet, 1, new String[] { "", "12/10/2026", "MRN100001", "Doe", "Jane", "05/12/1980", "F",
                    "V0001", "99284", "850", "1" });
            sheet.createRow(2); // blank trailing row, as Excel often leaves behind
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);

            AdapterOutcome outcome = adapter.adapt(out.toByteArray(), context());

            assertThat(outcome.rejections()).isEmpty();
            assertThat(outcome.events()).hasSize(1);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
