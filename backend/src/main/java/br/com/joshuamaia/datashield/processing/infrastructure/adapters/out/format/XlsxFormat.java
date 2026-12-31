package br.com.joshuamaia.datashield.processing.infrastructure.adapters.out.format;

import br.com.joshuamaia.datashield.detection.domain.ScanUnit;
import br.com.joshuamaia.datashield.processing.application.ports.out.DocumentFormat;
import br.com.joshuamaia.datashield.processing.domain.FileFormat;
import org.apache.poi.openxml4j.exceptions.OpenXML4JRuntimeException;
import org.apache.poi.ooxml.POIXMLException;
import org.apache.poi.openxml4j.util.ZipSecureFile;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Formulas are never evaluated: the output receives the last cached value as plain data. Comments, hyperlinks of
 * changed cells and document properties are dropped because they may repeat personal data.
 */
@Component
class XlsxFormat implements DocumentFormat {

    static {
        ZipSecureFile.setMinInflateRatio(0.01);
        ZipSecureFile.setMaxEntrySize(100L * 1024 * 1024);
        ZipSecureFile.setMaxTextSize(50L * 1024 * 1024);
    }

    @Override public FileFormat format() { return FileFormat.XLSX; }

    @Override
    public void read(InputStream in, Visitor visitor) throws IOException {
        try (XSSFWorkbook workbook = open(in)) {
            walk(workbook, unit -> {
                visitor.unit(unit);
                return unit.text();
            }, visitor, false);
        }
    }

    @Override
    public void rewrite(InputStream in, OutputStream out, Rewriter rewriter) throws IOException {
        try (XSSFWorkbook workbook = open(in)) {
            walk(workbook, rewriter, null, true);
            var properties = workbook.getProperties().getCoreProperties();
            properties.setCreator("DataShield");
            properties.setLastModifiedByUser("DataShield");
            properties.setTitle("");
            properties.setDescription("");
            properties.setKeywords("");
            workbook.write(out);
        }
    }

    private static XSSFWorkbook open(InputStream in) throws IOException {
        try {
            return new XSSFWorkbook(in);
        } catch (POIXMLException | OpenXML4JRuntimeException | IllegalArgumentException | IllegalStateException e) {
            throw new IOException("Malformed spreadsheet");
        }
    }

    private static void walk(Workbook workbook, Rewriter rewriter, Visitor visitor, boolean write) {
        DataFormatter formatter = new DataFormatter(Locale.ROOT);
        for (Sheet sheet : workbook) {
            Map<Integer, String> headers = null;
            for (Row row : sheet) {
                Map<Integer, String> names = new HashMap<>();
                for (Cell cell : row) {
                    String text = text(cell, formatter);
                    names.put(cell.getColumnIndex(), text);
                    String header = headers == null ? null : headers.get(cell.getColumnIndex());
                    String result = rewriter.rewrite(new ScanUnit(row.getRowNum() + 1, cell.getColumnIndex() + 1, header == null || header.isBlank() ? null : header, text));
                    if (write) store(cell, text, result);
                }
                if (headers == null) headers = names;
                else if (visitor != null) visitor.record();
            }
        }
    }

    private static void store(Cell cell, String text, String result) {
        if (cell.getCellComment() != null) cell.removeCellComment();
        if (!result.equals(text)) {
            if (cell.getHyperlink() != null) cell.removeHyperlink();
            if (cell.getCellType() == CellType.FORMULA) cell.removeFormula();
            cell.setCellValue(result);
        } else if (cell.getCellType() == CellType.FORMULA) {
            cell.removeFormula(); // keeps the cached value
        }
    }

    private static String text(Cell cell, DataFormatter formatter) {
        CellType type = cell.getCellType() == CellType.FORMULA ? cell.getCachedFormulaResultType() : cell.getCellType();
        return switch (type) {
            case STRING -> cell.getRichStringCellValue().getString();
            case NUMERIC -> {
                if (DateUtil.isCellDateFormatted(cell)) yield cell.getLocalDateTimeCellValue().toLocalDate().toString();
                double value = cell.getNumericCellValue();
                // Documents typed as numbers must not come out in scientific notation.
                yield value == Math.rint(value) && Math.abs(value) < 1e15 ? String.valueOf((long) value)
                        : cell.getCellType() == CellType.FORMULA ? String.valueOf(value) : formatter.formatCellValue(cell);
            }
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            default -> "";
        };
    }
}
