package br.com.joshuamaia.datashield.processing.infrastructure.adapters.out.format;

import br.com.joshuamaia.datashield.detection.domain.ScanUnit;
import br.com.joshuamaia.datashield.processing.application.ports.out.DocumentFormat;
import br.com.joshuamaia.datashield.processing.domain.FileFormat;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** Line by line, keeping the original line terminators. */
@Component
class TxtFormat implements DocumentFormat {

    @Override public FileFormat format() { return FileFormat.TXT; }

    @Override
    public void read(InputStream in, Visitor visitor) throws IOException {
        walk(TextDecoder.decode(in), unit -> {
            if (!unit.text().isBlank()) visitor.record();
            visitor.unit(unit);
            return unit.text();
        }, null);
    }

    @Override
    public void rewrite(InputStream in, OutputStream out, Rewriter rewriter) throws IOException {
        StringBuilder result = new StringBuilder();
        walk(TextDecoder.decode(in), rewriter, result);
        out.write(result.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static void walk(String text, Rewriter rewriter, StringBuilder out) {
        int line = 1;
        for (int start = 0; start < text.length(); line++) {
            int newline = text.indexOf('\n', start);
            int next = newline < 0 ? text.length() : newline + 1;
            int end = newline < 0 ? text.length() : newline;
            if (end > start && text.charAt(end - 1) == '\r') end--;
            String replacement = rewriter.rewrite(ScanUnit.line(line, text.substring(start, end)));
            if (out != null) out.append(replacement).append(text, end, next);
            start = next;
        }
    }
}
