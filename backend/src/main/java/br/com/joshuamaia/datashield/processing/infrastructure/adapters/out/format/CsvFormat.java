package br.com.joshuamaia.datashield.processing.infrastructure.adapters.out.format;

import br.com.joshuamaia.datashield.detection.domain.ScanUnit;
import br.com.joshuamaia.datashield.processing.application.ports.out.DocumentFormat;
import br.com.joshuamaia.datashield.processing.domain.FileFormat;
import org.apache.commons.csv.*;
import org.springframework.stereotype.Component;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** The first row names the columns; it is also analysed because some files have no header. */
@Component
class CsvFormat implements DocumentFormat {

    private static final Pattern NUMBER = Pattern.compile("[+-]?\\d+(?:[.,]\\d+)*");
    private static final int MAX_COLUMNS = 1_000;

    @Override public FileFormat format() { return FileFormat.CSV; }

    @Override
    public void read(InputStream in, Visitor visitor) throws IOException {
        walk(TextDecoder.decode(in), null, unit -> {
            visitor.unit(unit);
            return unit.text();
        }, visitor);
    }

    @Override
    public void rewrite(InputStream in, OutputStream out, Rewriter rewriter) throws IOException {
        String text = TextDecoder.decode(in);
        Writer writer = new OutputStreamWriter(out, StandardCharsets.UTF_8);
        CSVPrinter printer = new CSVPrinter(writer, layout(text).builder().setRecordSeparator(text.contains("\r\n") ? "\r\n" : "\n").get());
        walk(text, printer, rewriter, null);
        printer.flush();
    }

    private static void walk(String text, CSVPrinter printer, Rewriter rewriter, Visitor visitor) throws IOException {
        List<String> headers = null;
        try (CSVParser parser = CSVParser.parse(new StringReader(text), layout(text))) {
            for (CSVRecord row : parser) {
                if (row.size() > MAX_COLUMNS) throw new IOException("Too many columns");
                List<String> cells = new ArrayList<>(row.size());
                for (int i = 0; i < row.size(); i++) {
                    String header = headers != null && i < headers.size() ? headers.get(i) : null;
                    cells.add(rewriter.rewrite(new ScanUnit((int) row.getRecordNumber(), i + 1, header, row.get(i))));
                }
                if (headers == null) headers = row.toList();
                else if (visitor != null) visitor.record();
                if (printer != null) printer.printRecord(cells.stream().map(CsvFormat::neutralize).toList());
            }
        } catch (UncheckedIOException e) {
            throw e.getCause();
        }
    }

    /** CSV injection: a cell that a spreadsheet would read as a formula is turned into plain text. */
    static String neutralize(String cell) {
        if (cell.isEmpty() || "=+-@\t\r".indexOf(cell.charAt(0)) < 0 || NUMBER.matcher(cell).matches()) return cell;
        return "'" + cell;
    }

    private static CSVFormat layout(String text) {
        int end = text.indexOf('\n');
        String first = end < 0 ? text : text.substring(0, end);
        char delimiter = ',';
        long best = -1;
        for (char candidate : new char[]{',', ';', '\t', '|'}) {
            long count = first.chars().filter(c -> c == candidate).count();
            if (count > best) {
                best = count;
                delimiter = candidate;
            }
        }
        return CSVFormat.DEFAULT.builder().setDelimiter(delimiter).setIgnoreEmptyLines(true).get();
    }
}
