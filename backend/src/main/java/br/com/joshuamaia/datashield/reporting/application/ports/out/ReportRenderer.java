package br.com.joshuamaia.datashield.reporting.application.ports.out;

import br.com.joshuamaia.datashield.reporting.domain.ReportDocument;
import br.com.joshuamaia.datashield.reporting.domain.ReportMetadata.Format;

public interface ReportRenderer {
    Format format();
    byte[] render(ReportDocument document);
}
