package br.com.joshuamaia.datashield.processing.application.ports.out;

import br.com.joshuamaia.datashield.detection.domain.ScanUnit;
import br.com.joshuamaia.datashield.processing.domain.FileFormat;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Reads and rewrites one file format. Both operations must visit exactly the same units in the same order, which lets
 * the protection pass reuse the positions found by the scanning pass.
 */
public interface DocumentFormat {

    interface Visitor {
        void unit(ScanUnit unit);
        /** Signals the beginning of a logical record: row, object or line. */
        default void record() { }
    }

    @FunctionalInterface
    interface Rewriter {
        /** Returns the replacement, or the same text when nothing changes. */
        String rewrite(ScanUnit unit);
    }

    FileFormat format();
    void read(InputStream in, Visitor visitor) throws IOException;
    void rewrite(InputStream in, OutputStream out, Rewriter rewriter) throws IOException;
}
