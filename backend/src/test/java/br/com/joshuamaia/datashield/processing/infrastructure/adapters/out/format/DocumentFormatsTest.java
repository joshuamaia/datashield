package br.com.joshuamaia.datashield.processing.infrastructure.adapters.out.format;

import br.com.joshuamaia.datashield.detection.domain.ScanUnit;
import br.com.joshuamaia.datashield.processing.application.ports.out.DocumentFormat;
import br.com.joshuamaia.datashield.shared.domain.DataShieldException;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.*;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

class DocumentFormatsTest {

    private static InputStream in(String text) { return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)); }

    private static List<ScanUnit> read(DocumentFormat format, InputStream in) throws IOException {
        List<ScanUnit> units = new ArrayList<>();
        format.read(in, units::add);
        return units;
    }

    private static String rewrite(DocumentFormat format, String text) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        format.rewrite(in(text), out, unit -> unit.text().replace("secret", "***"));
        return out.toString(StandardCharsets.UTF_8);
    }

    @Test void txtKeepsLineEndings() throws IOException {
        assertThat(rewrite(new TxtFormat(), "a secret\r\n\r\nb\nsecret")).isEqualTo("a ***\r\n\r\nb\n***");
        assertThat(read(new TxtFormat(), in("x\ny"))).extracting(ScanUnit::line).containsExactly(1, 2);
    }

    @Test void legacyEncodingBecomesUtf8() throws IOException {
        assertThat(read(new TxtFormat(), new ByteArrayInputStream("ação".getBytes(Charset.forName("windows-1252"))))).singleElement().extracting(ScanUnit::text).isEqualTo("ação");
    }

    @Test void binaryIsNotText() { assertThatThrownBy(() -> read(new TxtFormat(), in("a\0b"))).isInstanceOf(DataShieldException.class); }

    @Test void csvUsesHeaderDelimiterAndQuotes() throws IOException {
        String csv = "nome;nota\n\"a;b\";secret\n";
        assertThat(read(new CsvFormat(), in(csv))).extracting(ScanUnit::fieldName).containsExactly(null, null, "nome", "nota");
        assertThat(rewrite(new CsvFormat(), csv)).isEqualTo("nome;nota\n\"a;b\";***\n");
    }

    @ParameterizedTest @ValueSource(strings = {"=1+1", "+cmd", "-2+3", "@SUM(A1)", "=HYPERLINK(1)"})
    void csvFormulasAreNeutralised(String formula) throws IOException { assertThat(rewrite(new CsvFormat(), "a,b\n" + formula + ",1\n")).contains("'" + formula); }

    @Test void csvNumbersAreKept() throws IOException { assertThat(rewrite(new CsvFormat(), "a,b\n-12.5,+7\n")).isEqualTo("a,b\n-12.5,+7\n"); }

    @Test void jsonPreservesStructureAndTypes() throws IOException {
        String json = "{\"a\":\"secret\",\"n\":1.50,\"big\":12345678901234567890.123456789,\"l\":[true,null,{\"b\":\"x\"}]}";
        assertThat(rewrite(new JsonFormat(), json).replaceAll("\\s", "")).isEqualTo("{\"a\":\"***\",\"n\":1.50,\"big\":12345678901234567890.123456789,\"l\":[true,null,{\"b\":\"x\"}]}");
        assertThat(read(new JsonFormat(), in(json))).extracting(ScanUnit::fieldName).containsExactly("a", "n", "big", "b");
    }

    @Test void jsonFieldNameReturnsAfterNesting() throws IOException {
        assertThat(read(new JsonFormat(), in("{\"tags\":[{\"x\":\"1\"},\"two\"]}"))).extracting(ScanUnit::fieldName).containsExactly("x", "tags");
    }

    @ParameterizedTest @ValueSource(strings = {"{", "{\"a\":}", "[1,2", "{\"a\":1} x", "{} {}"})
    void malformedJson(String json) { assertThatThrownBy(() -> read(new JsonFormat(), in(json))).isInstanceOf(IOException.class).hasNoCause(); }

    @Test void deeplyNestedJsonIsRefused() { assertThatThrownBy(() -> read(new JsonFormat(), in("[".repeat(10_000)))).isInstanceOf(IOException.class); }

    @Test void xmlPreservesStructure() throws IOException {
        String xml = "<r xmlns:p=\"urn:x\"><p:a t=\"secret\">1 &lt; secret</p:a><b/></r>";
        assertThat(rewrite(new XmlFormat(), xml)).contains("<r xmlns:p=\"urn:x\"><p:a t=\"***\">1 &lt; ***</p:a><b></b></r>");
        assertThat(read(new XmlFormat(), in(xml))).extracting(ScanUnit::fieldName).containsExactly("t", "a");
    }

    @ParameterizedTest @ValueSource(strings = {
            "<!DOCTYPE r [<!ENTITY x SYSTEM \"file:///etc/passwd\">]><r>&x;</r>",
            "<!DOCTYPE r SYSTEM \"http://192.0.2.1/evil.dtd\"><r/>",
            "<!DOCTYPE l [<!ENTITY a \"aaaa\"><!ENTITY b \"&a;&a;\">]><l>&b;</l>"})
    void xmlExternalEntitiesAreRefused(String xml) {
        assertThatThrownBy(() -> read(new XmlFormat(), in(xml))).isInstanceOfSatisfying(DataShieldException.class, e -> assertThat(e.code()).isEqualTo("XML_DOCTYPE_NOT_ALLOWED"));
    }

    @ParameterizedTest @ValueSource(strings = {"<a>", "<a></b>", "text", "<a>&undefined;</a>"})
    void malformedXml(String xml) { assertThatThrownBy(() -> read(new XmlFormat(), in(xml))).isInstanceOf(IOException.class); }

    @Test void xlsxRemovesFormulasAndKeepsValues() throws IOException {
        ByteArrayOutputStream file = new ByteArrayOutputStream();
        try (XSSFWorkbook book = new XSSFWorkbook()) {
            Sheet sheet = book.createSheet("Dados");
            sheet.createRow(0).createCell(0).setCellValue("nome");
            sheet.getRow(0).createCell(1).setCellValue("total");
            Row row = sheet.createRow(1);
            row.createCell(0).setCellValue("secret");
            row.createCell(1).setCellFormula("20+22");
            row.createCell(2).setCellValue(12345678909d);
            book.getCreationHelper().createFormulaEvaluator().evaluateAll();
            book.write(file);
        }
        XlsxFormat format = new XlsxFormat();
        assertThat(read(format, new ByteArrayInputStream(file.toByteArray()))).extracting(ScanUnit::text).containsExactly("nome", "total", "secret", "42", "12345678909");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        format.rewrite(new ByteArrayInputStream(file.toByteArray()), out, u -> u.text().replace("secret", "***"));
        try (XSSFWorkbook book = new XSSFWorkbook(new ByteArrayInputStream(out.toByteArray()))) {
            Row row = book.getSheet("Dados").getRow(1);
            assertThat(row.getCell(0).getStringCellValue()).isEqualTo("***");
            assertThat(row.getCell(1).getCellType()).isEqualTo(CellType.NUMERIC);
            assertThat(row.getCell(1).getNumericCellValue()).isEqualTo(42);
        }
    }

    @Test void brokenSpreadsheet() { assertThatThrownBy(() -> read(new XlsxFormat(), in("PK\u0003\u0004nope"))).isInstanceOf(IOException.class); }
}
