package com.cdip.producer.adapter.excel;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import com.cdip.common.event.CanonicalEvent;
import com.cdip.common.event.SourceFormat;
import com.cdip.producer.adapter.AdapterContext;
import com.cdip.producer.adapter.AdapterOutcome;
import com.cdip.producer.adapter.AdapterRejection;
import com.cdip.producer.adapter.FormatAdapter;
import com.cdip.producer.adapter.tabular.RowValues;
import com.cdip.producer.adapter.tabular.TabularRowMapper;

/**
 * STR-10 (Excel): a workbook POI itself can open, with every data row's {@code feed_field_mapping}
 * -required columns present and non-blank. {@code feed_field_mapping.source} is a column letter
 * ("A", "B", ...) rather than a header name, read from the first sheet; row 1 is a human-readable
 * label row and is always skipped.
 */
public final class ExcelAdapter implements FormatAdapter {

    private static final int HEADER_ROWS = 1;

    @Override
    public SourceFormat format() {
        return SourceFormat.XLSX;
    }

    @Override
    public AdapterOutcome adapt(byte[] content, AdapterContext context) {
        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(content))) {
            Sheet sheet = workbook.getSheetAt(0);
            DataFormatter formatter = new DataFormatter();
            List<CanonicalEvent> events = new ArrayList<>();
            List<AdapterRejection> rejections = new ArrayList<>();

            for (int rowIndex = HEADER_ROWS; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
                Row row = sheet.getRow(rowIndex);
                if (row == null || isBlankRow(row, formatter)) {
                    continue;
                }
                String recordRef = String.valueOf(rowIndex + 1);
                String rowText = rowText(row, formatter);
                RowValues values = source -> cellValue(row, source, formatter);
                String trackingId = UUID.nameUUIDFromBytes(
                                (context.sourceFileId() + "|" + recordRef + "|" + rowText)
                                        .getBytes(StandardCharsets.UTF_8))
                        .toString();

                TabularRowMapper.Result result = TabularRowMapper.map(context.fieldMappings(), values,
                        SourceFormat.XLSX, context, trackingId, recordRef, "STR-10");
                if (result.rejected()) {
                    rejections.add(new AdapterRejection(result.rejectedRuleId(), recordRef,
                            result.rejectedMessage(), rowText));
                } else {
                    events.add(result.event());
                }
            }
            return new AdapterOutcome(List.copyOf(events), List.copyOf(rejections));
        } catch (IOException | RuntimeException e) {
            return new AdapterOutcome(List.of(), List.of(new AdapterRejection("STR-10", "file",
                    "Content is not a readable workbook (" + e.getClass().getSimpleName() + ")", "")));
        }
    }

    private static String cellValue(Row row, String columnLetter, DataFormatter formatter) {
        int columnIndex = CellReference.convertColStringToIndex(columnLetter);
        Cell cell = row.getCell(columnIndex);
        if (cell == null) {
            return null;
        }
        String value = formatter.formatCellValue(cell).trim();
        return value.isEmpty() ? null : value;
    }

    private static boolean isBlankRow(Row row, DataFormatter formatter) {
        for (Cell cell : row) {
            if (!formatter.formatCellValue(cell).isBlank()) {
                return false;
            }
        }
        return true;
    }

    private static String rowText(Row row, DataFormatter formatter) {
        StringBuilder sb = new StringBuilder();
        for (Cell cell : row) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(formatter.formatCellValue(cell));
        }
        return sb.toString();
    }
}
