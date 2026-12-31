package br.com.joshuamaia.datashield.reporting.infrastructure.adapters.out;

import br.com.joshuamaia.datashield.reporting.application.ports.out.ReportRenderer;
import br.com.joshuamaia.datashield.reporting.domain.ReportDocument;
import br.com.joshuamaia.datashield.reporting.domain.ReportMetadata.Format;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.openpdf.text.*;
import org.openpdf.text.Font;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Function;

@Configuration
class Renderers {

    private record Renderer(Format format, Function<ReportDocument, byte[]> action) implements ReportRenderer {
        @Override public byte[] render(ReportDocument document) { return action.apply(document); }
    }

    @Bean ReportRenderer jsonReport(JsonMapper mapper) {
        return new Renderer(Format.JSON, d -> mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(d));
    }

    @Bean ReportRenderer csvReport() { return new Renderer(Format.CSV, Renderers::csv); }

    @Bean ReportRenderer pdfReport() { return new Renderer(Format.PDF, Renderers::pdf); }

    private static byte[] csv(ReportDocument d) {
        StringWriter out = new StringWriter().append('\uFEFF'); // lets spreadsheets recognise UTF-8
        try (CSVPrinter printer = new CSVPrinter(out, CSVFormat.EXCEL)) {
            boolean single = d.sections().size() == 1;
            for (ReportDocument.Section section : d.sections()) {
                if (!single) printer.printRecord(section.heading());
                printer.printRecord(section.columns());
                for (List<String> row : section.rows()) printer.printRecord(row.stream().map(Renderers::neutralize).toList());
                if (!single) printer.println();
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String neutralize(String cell) {
        return !cell.isEmpty() && "=+-@\t\r".indexOf(cell.charAt(0)) >= 0 && !cell.matches("[+-]?\\d+(\\.\\d+)?") ? "'" + cell : cell;
    }

    private static byte[] pdf(ReportDocument d) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        boolean wide = d.sections().stream().anyMatch(s -> s.columns().size() > 6);
        Document document = new Document(wide ? PageSize.A4.rotate() : PageSize.A4, 36, 36, 40, 40);
        PdfWriter.getInstance(document, out);
        document.addTitle(d.title());
        document.addCreator("DataShield");
        document.open();
        Color brand = new Color(14, 116, 144);
        document.add(new Paragraph("DataShield", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, brand)));
        document.add(new Paragraph(d.title(), FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18)));
        document.add(new Paragraph(d.generatedAt().toString().substring(0, 19).replace('T', ' ') + " UTC", FontFactory.getFont(FontFactory.HELVETICA, 9, Color.GRAY)));
        Font head = FontFactory.getFont(FontFactory.HELVETICA_BOLD, wide ? 6.5f : 9, Color.WHITE);
        Font body = FontFactory.getFont(FontFactory.HELVETICA, wide ? 6 : 9);
        for (ReportDocument.Section section : d.sections()) {
            Paragraph heading = new Paragraph(section.heading(), FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12));
            heading.setSpacingBefore(14);
            heading.setSpacingAfter(6);
            document.add(heading);
            PdfPTable table = new PdfPTable(section.columns().size());
            table.setWidthPercentage(100);
            table.setHeaderRows(1);
            section.columns().forEach(c -> table.addCell(cell(c, head, brand)));
            section.rows().forEach(row -> row.forEach(value -> table.addCell(cell(value, body, null))));
            document.add(table);
        }
        Paragraph disclaimer = new Paragraph(d.disclaimer(), FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 8, Color.GRAY));
        disclaimer.setSpacingBefore(16);
        document.add(disclaimer);
        document.close();
        return out.toByteArray();
    }

    private static PdfPCell cell(String text, Font font, Color background) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setPadding(4);
        cell.setBorderColor(new Color(203, 213, 225));
        if (background != null) cell.setBackgroundColor(background);
        return cell;
    }
}
