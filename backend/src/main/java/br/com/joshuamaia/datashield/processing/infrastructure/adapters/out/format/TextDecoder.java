package br.com.joshuamaia.datashield.processing.infrastructure.adapters.out.format;

import br.com.joshuamaia.datashield.shared.domain.DataShieldException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.*;

/** Reads UTF-8 and falls back to Windows-1252, common in spreadsheets exported in Brazil. Output is always UTF-8. */
final class TextDecoder {

    private TextDecoder() { }

    static String decode(InputStream in) throws IOException {
        byte[] bytes = in.readAllBytes();
        for (byte b : bytes) if (b == 0) throw DataShieldException.invalid("BINARY_CONTENT", "The file is not plain text");
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            text = new String(bytes, Charset.forName("windows-1252"));
        }
        return text.startsWith("\uFEFF") ? text.substring(1) : text;
    }
}
