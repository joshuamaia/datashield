package br.com.joshuamaia.datashield.processing.infrastructure.adapters.out.format;

import br.com.joshuamaia.datashield.detection.domain.ScanUnit;
import br.com.joshuamaia.datashield.processing.application.ports.out.DocumentFormat;
import br.com.joshuamaia.datashield.processing.domain.FileFormat;
import org.springframework.stereotype.Component;
import tools.jackson.core.*;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayDeque;
import java.util.Deque;

/** Streaming, so memory does not grow with the document. Keys are preserved; only values are analysed. */
@Component
class JsonFormat implements DocumentFormat {

    private static final JsonFactory FACTORY = JsonFactory.builder()
            .streamReadConstraints(StreamReadConstraints.builder().maxNestingDepth(100).maxStringLength(5_000_000).maxNumberLength(500).build())
            .build();
    private static final JsonMapper MAPPER = JsonMapper.builder(FACTORY).build();

    @Override public FileFormat format() { return FileFormat.JSON; }

    @Override
    public void read(InputStream in, Visitor visitor) throws IOException {
        walk(in, null, unit -> {
            visitor.unit(unit);
            return unit.text();
        }, visitor);
    }

    @Override
    public void rewrite(InputStream in, OutputStream out, Rewriter rewriter) throws IOException {
        try (JsonGenerator generator = MAPPER.writerWithDefaultPrettyPrinter().createGenerator(out)) {
            walk(in, generator, rewriter, null);
        }
    }

    private static void walk(InputStream in, JsonGenerator out, Rewriter rewriter, Visitor visitor) throws IOException {
        Deque<String> names = new ArrayDeque<>();
        String name = "";
        int depth = 0;
        boolean finished = false;
        long records = 0;
        try (JsonParser parser = MAPPER.createParser(in)) {
            for (JsonToken token; (token = parser.nextToken()) != null; ) {
                if (finished) throw new IOException("Trailing content");
                switch (token) {
                    case PROPERTY_NAME -> name = parser.currentName();
                    case START_OBJECT, START_ARRAY -> {
                        // Records are the objects of a list; a document without lists is a single record.
                        if (token == JsonToken.START_OBJECT && parser.streamReadContext().getParent().inArray()) {
                            records++;
                            if (visitor != null) visitor.record();
                        }
                        names.push(name);
                        depth++;
                    }
                    case END_OBJECT, END_ARRAY -> {
                        name = names.pop();
                        finished = --depth == 0;
                    }
                    default -> { }
                }
                if (token == JsonToken.VALUE_STRING || token.isNumeric()) {
                    TokenStreamLocation at = parser.currentTokenLocation();
                    String text = parser.getString();
                    String result = rewriter.rewrite(new ScanUnit(at.getLineNr(), at.getColumnNr(), name.isEmpty() ? null : name, text));
                    if (out != null) {
                        // Numbers are copied as text: converting them to double would lose digits.
                        if (result.equals(text) && token.isNumeric()) out.writeNumber(text);
                        else if (result.equals(text)) out.copyCurrentEvent(parser);
                        else out.writeString(result);
                    }
                    finished = depth == 0;
                } else if (out != null) {
                    out.copyCurrentEvent(parser);
                }
            }
        } catch (JacksonException e) {
            // The original message quotes the document, so it is not propagated.
            throw new IOException("Malformed JSON");
        }
        if (depth != 0) throw new IOException("Malformed JSON");
        if (records == 0 && visitor != null) visitor.record();
    }
}
