package br.com.joshuamaia.datashield.processing.infrastructure.adapters.out.format;

import br.com.joshuamaia.datashield.detection.domain.ScanUnit;
import br.com.joshuamaia.datashield.processing.application.ports.out.DocumentFormat;
import br.com.joshuamaia.datashield.processing.domain.FileFormat;
import br.com.joshuamaia.datashield.shared.domain.DataShieldException;
import org.springframework.stereotype.Component;

import javax.xml.stream.*;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayDeque;
import java.util.Deque;

import static javax.xml.stream.XMLStreamConstants.*;

/** StAX with DTDs and external entities disabled; a document that declares a DOCTYPE is refused (XXE, billion laughs). */
@Component
class XmlFormat implements DocumentFormat {

    private static final int MAX_DEPTH = 100;

    @Override public FileFormat format() { return FileFormat.XML; }

    @Override
    public void read(InputStream in, Visitor visitor) throws IOException {
        walk(in, null, unit -> {
            visitor.unit(unit);
            return unit.text();
        }, visitor);
    }

    @Override
    public void rewrite(InputStream in, OutputStream out, Rewriter rewriter) throws IOException {
        try {
            XMLStreamWriter writer = XMLOutputFactory.newDefaultFactory().createXMLStreamWriter(out, "UTF-8");
            writer.writeStartDocument("UTF-8", "1.0");
            walk(in, writer, rewriter, null);
            writer.writeEndDocument();
            writer.flush();
        } catch (XMLStreamException e) {
            throw new IOException("The XML document could not be written");
        }
    }

    private static XMLInputFactory secureFactory() {
        XMLInputFactory factory = XMLInputFactory.newDefaultFactory();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        factory.setProperty(XMLInputFactory.IS_REPLACING_ENTITY_REFERENCES, true);
        factory.setProperty(XMLInputFactory.IS_COALESCING, true);
        factory.setXMLResolver((publicId, systemId, baseUri, namespace) -> { throw new XMLStreamException("External access is disabled"); });
        return factory;
    }

    private static void walk(InputStream in, XMLStreamWriter out, Rewriter rewriter, Visitor visitor) throws IOException {
        Deque<String> path = new ArrayDeque<>();
        try {
            XMLStreamReader reader = secureFactory().createXMLStreamReader(in);
            while (reader.hasNext()) {
                switch (reader.next()) {
                    case DTD, ENTITY_REFERENCE, ENTITY_DECLARATION ->
                            throw DataShieldException.invalid("XML_DOCTYPE_NOT_ALLOWED", "Documents with DOCTYPE or custom entities are not accepted");
                    case START_ELEMENT -> {
                        path.push(reader.getLocalName());
                        if (path.size() > MAX_DEPTH) throw new IOException("The XML document is too deep");
                        if (visitor != null && path.size() == 2) visitor.record();
                        startElement(reader, out, rewriter);
                    }
                    case END_ELEMENT -> {
                        path.pop();
                        if (out != null) out.writeEndElement();
                    }
                    case CHARACTERS, CDATA -> {
                        String text = reader.getText();
                        String result = text.isBlank() ? text : rewriter.rewrite(unit(reader, path.peek(), text));
                        if (out != null) out.writeCharacters(result);
                    }
                    case SPACE -> { if (out != null) out.writeCharacters(reader.getText()); }
                    case COMMENT -> {
                        String result = rewriter.rewrite(unit(reader, null, reader.getText()));
                        if (out != null) out.writeComment(result.replace("--", "- -"));
                    }
                    default -> { }
                }
            }
        } catch (XMLStreamException e) {
            throw new IOException("Malformed XML");
        }
    }

    private static void startElement(XMLStreamReader reader, XMLStreamWriter out, Rewriter rewriter) throws XMLStreamException {
        if (out != null) {
            if (reader.getNamespaceURI() == null) out.writeStartElement(reader.getLocalName());
            else out.writeStartElement(reader.getPrefix() == null ? "" : reader.getPrefix(), reader.getLocalName(), reader.getNamespaceURI());
            for (int i = 0; i < reader.getNamespaceCount(); i++) {
                if (reader.getNamespacePrefix(i) == null) out.writeDefaultNamespace(reader.getNamespaceURI(i));
                else out.writeNamespace(reader.getNamespacePrefix(i), reader.getNamespaceURI(i));
            }
        }
        for (int i = 0; i < reader.getAttributeCount(); i++) {
            String result = rewriter.rewrite(unit(reader, reader.getAttributeLocalName(i), reader.getAttributeValue(i)));
            if (out == null) continue;
            if (reader.getAttributeNamespace(i) == null || reader.getAttributeNamespace(i).isEmpty()) out.writeAttribute(reader.getAttributeLocalName(i), result);
            else out.writeAttribute(reader.getAttributePrefix(i), reader.getAttributeNamespace(i), reader.getAttributeLocalName(i), result);
        }
    }

    private static ScanUnit unit(XMLStreamReader reader, String name, String text) {
        return new ScanUnit(Math.max(1, reader.getLocation().getLineNumber()), Math.max(1, reader.getLocation().getColumnNumber()), name, text);
    }
}
