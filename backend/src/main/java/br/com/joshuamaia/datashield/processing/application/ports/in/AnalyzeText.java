package br.com.joshuamaia.datashield.processing.application.ports.in;

import br.com.joshuamaia.datashield.processing.domain.*;
import br.com.joshuamaia.datashield.risk.domain.RiskAssessor;
import br.com.joshuamaia.datashield.risk.domain.ExposedData;
import br.com.joshuamaia.datashield.risk.domain.Exposure;
import br.com.joshuamaia.datashield.policy.domain.PolicyEngine;
import br.com.joshuamaia.datashield.policy.domain.PolicySubject.Purpose;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.*;

import java.util.List;
import java.util.UUID;

public interface AnalyzeText {
    /** @param maskedValue shown to the user once and never stored */
    record MaskedFinding(Finding finding, String maskedValue, LocalizedText justification) { }
    record Report(Analysis analysis, List<MaskedFinding> findings, boolean truncated, RiskAssessor.Assessment risk) { }
    record ProtectedText(String content, int findings, int protectedCount, List<ProcessFiles.PreviewRow> changes, UUID encryptionKeyId,
                         List<ExposedData> groups, RiskAssessor.Assessment risk) { }

    Report scan(CurrentUser user, String label, String text, FileFormat format, Exposure exposure, String correlationId);
    /** Applies the active policies (and the recommended technique when nothing matches) without persisting anything. */
    ProtectedText protect(CurrentUser user, String text, FileFormat format, Purpose purpose, Exposure exposure, boolean protectUnmatched);
    /** Same transformation with an explicit set of policies, used by the interactive laboratories. */
    ProtectedText protectWith(CurrentUser user, String text, FileFormat format, PolicyEngine policies, Purpose purpose, Exposure exposure, boolean protectUnmatched);
    Analysis get(CurrentUser user, UUID id);
    PageResult<Analysis> list(CurrentUser user, int page, int size);
    PageResult<Finding> findings(CurrentUser user, UUID analysisId, int page, int size);
    Analysis reclassify(CurrentUser user, UUID analysisId, UUID findingId, ClassificationLevel level, String reason);
    void delete(CurrentUser user, UUID id);
}
