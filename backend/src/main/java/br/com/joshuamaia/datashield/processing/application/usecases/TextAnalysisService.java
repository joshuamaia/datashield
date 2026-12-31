package br.com.joshuamaia.datashield.processing.application.usecases;

import br.com.joshuamaia.datashield.classification.application.ports.in.ManageClassification;
import br.com.joshuamaia.datashield.classification.domain.ClassificationMatrix;
import br.com.joshuamaia.datashield.detection.application.ports.in.BuildDetectionEngine;
import br.com.joshuamaia.datashield.detection.domain.DetectionEngine;
import br.com.joshuamaia.datashield.detection.domain.ScanUnit;
import br.com.joshuamaia.datashield.policy.application.ports.in.ManagePolicies;
import br.com.joshuamaia.datashield.policy.domain.PolicySubject.Purpose;
import br.com.joshuamaia.datashield.processing.application.ports.in.AnalyzeText;
import br.com.joshuamaia.datashield.processing.application.ports.out.AnalysisRepository;
import br.com.joshuamaia.datashield.processing.application.ports.out.DocumentFormat;
import br.com.joshuamaia.datashield.processing.domain.*;
import br.com.joshuamaia.datashield.protection.application.ports.in.ProtectValues;
import br.com.joshuamaia.datashield.protection.domain.Masker;
import br.com.joshuamaia.datashield.risk.application.ports.in.AssessRisk;
import br.com.joshuamaia.datashield.cryptography.application.ports.in.DatasetCipher;
import br.com.joshuamaia.datashield.policy.domain.PolicyEngine;
import br.com.joshuamaia.datashield.risk.domain.ExposedData;
import br.com.joshuamaia.datashield.risk.domain.Exposure;
import br.com.joshuamaia.datashield.risk.domain.RiskAssessor;
import br.com.joshuamaia.datashield.shared.application.AuditTrail;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.*;

@Service
public class TextAnalysisService implements AnalyzeText {

    /** Occurrences returned and stored individually; counters always consider all of them. */
    static final int MAX_LISTED = 2_000;

    private final BuildDetectionEngine engines;
    private final ManageClassification classification;
    private final ManagePolicies policies;
    private final ProtectValues protection;
    private final AssessRisk risk;
    private final DatasetCipher ciphers;
    private final AnalysisRepository repository;
    private final AuditTrail audit;
    private final Clock clock;
    private final Map<FileFormat, DocumentFormat> formats = new EnumMap<>(FileFormat.class);

    public TextAnalysisService(BuildDetectionEngine engines, ManageClassification classification, ManagePolicies policies, ProtectValues protection,
                               AssessRisk risk, DatasetCipher ciphers, AnalysisRepository repository, AuditTrail audit, Clock clock, List<DocumentFormat> formats) {
        this.engines = engines;
        this.classification = classification;
        this.policies = policies;
        this.protection = protection;
        this.risk = risk;
        this.ciphers = ciphers;
        this.repository = repository;
        this.audit = audit;
        this.clock = clock;
        formats.forEach(f -> this.formats.put(f.format(), f));
    }

    @Override
    @Transactional
    public Report scan(CurrentUser user, String label, String text, FileFormat format, Exposure exposure, String correlationId) {
        long start = System.nanoTime();
        ContentPipeline pipeline = new ContentPipeline(engines.forOwner(user.id()), engines.nativeEngine());
        // Values are masked while the text is still in memory; nothing else keeps a reference to them.
        ClassificationMatrix.Suggestion overall = locate(pipeline, text, format);
        RiskAssessor.Assessment assessment = risk.evaluate(pipeline.exposedData(), pipeline.records(), exposure);
        UUID id = UUID.randomUUID();
        Analysis analysis = AnalysisFactory.create(id, user.id(), Analysis.Source.TEXT, safeLabel(engines.nativeEngine(), label), format, pipeline, overall,
                assessment, correlationId, (System.nanoTime() - start) / 1_000_000, clock.instant());
        List<String> masked = maskedValues(pipeline, text, format);
        List<MaskedFinding> findings = new ArrayList<>();
        for (int i = 0; i < Math.min(MAX_LISTED, pipeline.items().size()); i++) {
            var item = pipeline.items().get(i);
            findings.add(new MaskedFinding(pipeline.toFinding(id, item), masked.get(i), item.suggestion.justification()));
        }
        repository.save(analysis, findings.stream().map(MaskedFinding::finding).toList());
        audit.record(AuditTrail.Entry.success(user, "TEXT_SCANNED").processing(id).correlation(correlationId)
                .measured(analysis.summary().total(), analysis.durationMs()).with(Map.of("format", format.name(), "level", overall.level().name())));
        return new Report(analysis, findings, pipeline.items().size() > findings.size(), assessment);
    }

    @Override
    public ProtectedText protect(CurrentUser user, String text, FileFormat format, Purpose purpose, Exposure exposure, boolean protectUnmatched) {
        ProtectedText result = protectWith(user, text, format, policies.activeEngine(), purpose, exposure, protectUnmatched);
        audit.record(AuditTrail.Entry.success(user, "TEXT_PROTECTED").measured(result.findings(), 0));
        return result;
    }

    @Override
    public ProtectedText protectWith(CurrentUser user, String text, FileFormat format, PolicyEngine engine, Purpose purpose, Exposure exposure, boolean protectUnmatched) {
        ContentPipeline pipeline = new ContentPipeline(engines.forOwner(user.id()), engines.nativeEngine());
        locate(pipeline, text, format);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        LazyCipher cipher = new LazyCipher(ciphers, user.id());
        var context = protection.newContext(user.id(), "text", cipher);
        try {
            pipeline.protect(handler(format), stream(text), out, engine, purpose, protectUnmatched, protection, context, n -> { });
        } catch (IOException e) {
            throw malformed();
        }
        List<ExposedData> groups = pipeline.exposedData();
        return new ProtectedText(out.toString(StandardCharsets.UTF_8), pipeline.items().size(), pipeline.protectedCount(), pipeline.preview(), cipher.keyId(),
                groups, risk.evaluate(groups, pipeline.records(), exposure));
    }

    @Override @Transactional(readOnly = true)
    public Analysis get(CurrentUser user, UUID id) {
        return repository.findByIdAndOwner(id, user.id()).orElseThrow(() -> DataShieldException.notFound("Analysis"));
    }

    @Override @Transactional(readOnly = true)
    public PageResult<Analysis> list(CurrentUser user, int page, int size) { return repository.findByOwner(user.id(), page, size); }

    @Override @Transactional(readOnly = true)
    public PageResult<Finding> findings(CurrentUser user, UUID analysisId, int page, int size) {
        return repository.findings(get(user, analysisId).id(), page, size);
    }

    @Override
    @Transactional
    public Analysis reclassify(CurrentUser user, UUID analysisId, UUID findingId, ClassificationLevel level, String reason) {
        Analysis analysis = get(user, analysisId);
        List<Finding> all = new ArrayList<>(repository.allFindings(analysisId));
        Finding current = all.stream().filter(f -> f.id().equals(findingId)).findFirst().orElseThrow(() -> DataShieldException.notFound("Finding"));
        Finding changed = current.reclassify(level, redact(reason), user.username(), clock.instant());
        all.set(all.indexOf(current), changed);
        Map<ClassificationLevel, Integer> levels = new EnumMap<>(ClassificationLevel.class);
        levels.putAll(analysis.summary().byLevel());
        levels.computeIfPresent(current.level(), (k, n) -> n > 1 ? n - 1 : null);
        levels.merge(level, 1, Integer::sum);
        ClassificationLevel highest = levels.keySet().stream().max(Comparator.naturalOrder()).orElse(ClassificationLevel.PUBLIC);
        var overall = classification.matrix().classifySet(analysis.summary().byType().keySet(), highest);
        Analysis updated = analysis.reclassified(overall.level(), overall.justification(), levels);
        repository.update(updated, changed);
        audit.record(AuditTrail.Entry.success(user, "FINDING_RECLASSIFIED").processing(analysisId)
                .with(Map.of("from", current.level().name(), "to", level.name(), "dataType", current.type().name())));
        return updated;
    }

    @Override
    @Transactional
    public void delete(CurrentUser user, UUID id) {
        repository.delete(get(user, id).id());
        audit.record(AuditTrail.Entry.success(user, "ANALYSIS_DELETED").processing(id));
    }

    /** File names and free-text reasons may contain personal data themselves, so they are masked before being stored. */
    static String safeLabel(DetectionEngine engine, String label) {
        if (label == null || label.isBlank()) return null;
        String name = label.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}<>:\"|?*]", "").strip();
        return redact(engine, name.length() > 120 ? name.substring(name.length() - 120) : name);
    }

    private String redact(String text) { return redact(engines.nativeEngine(), text); }

    private static String redact(DetectionEngine engine, String text) {
        // An underscore-separated file name still has to be recognised as separate words.
        ScanUnit unit = ScanUnit.line(1, text.replace('_', ' '));
        StringBuilder out = new StringBuilder(text);
        for (var d : engine.scan(unit).reversed()) out.replace(d.start(), d.end(), "[" + d.type() + "]");
        return out.toString();
    }

    private ClassificationMatrix.Suggestion locate(ContentPipeline pipeline, String text, FileFormat format) {
        try {
            pipeline.scan(handler(format), stream(text), n -> { });
        } catch (IOException e) {
            throw malformed();
        }
        return pipeline.classify(classification.matrix());
    }

    private List<String> maskedValues(ContentPipeline pipeline, String text, FileFormat format) {
        List<String> masked = new ArrayList<>();
        try {
            pipeline.eachValue(handler(format), stream(text), (item, value) -> {
                if (masked.size() < MAX_LISTED) masked.add(Masker.partial(value, item.detection.type()));
            });
        } catch (IOException e) {
            throw malformed();
        }
        return masked;
    }

    private DocumentFormat handler(FileFormat format) {
        if (format == FileFormat.XLSX) throw DataShieldException.invalid("UNSUPPORTED_FILE_TYPE", "Spreadsheets must be uploaded as files");
        return formats.get(format);
    }

    private static ByteArrayInputStream stream(String text) { return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)); }

    private static DataShieldException malformed() { return DataShieldException.invalid("MALFORMED_CONTENT", "The content does not match the selected format"); }
}
