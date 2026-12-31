package br.com.joshuamaia.datashield.playground.application.usecases;

import br.com.joshuamaia.datashield.detection.application.ports.in.BuildDetectionEngine;
import br.com.joshuamaia.datashield.detection.domain.DetectionEngine;
import br.com.joshuamaia.datashield.detection.domain.ScanUnit;
import br.com.joshuamaia.datashield.playground.application.ports.in.Playground;
import br.com.joshuamaia.datashield.playground.application.ports.out.ScenarioCatalog;
import br.com.joshuamaia.datashield.playground.domain.*;
import br.com.joshuamaia.datashield.policy.domain.*;
import br.com.joshuamaia.datashield.processing.application.ports.in.AnalyzeText;
import br.com.joshuamaia.datashield.processing.application.ports.in.AnalyzeText.ProtectedText;
import br.com.joshuamaia.datashield.processing.application.ports.out.DocumentFormat;
import br.com.joshuamaia.datashield.protection.domain.KAnonymity;
import br.com.joshuamaia.datashield.risk.application.ports.in.AssessRisk;
import br.com.joshuamaia.datashield.risk.domain.*;
import br.com.joshuamaia.datashield.shared.application.AuditTrail;
import br.com.joshuamaia.datashield.shared.application.CurrentUser;
import br.com.joshuamaia.datashield.shared.domain.*;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;

/** The laboratories run on the same engines as the rest of the platform; only the data is fictitious. */
@Service
public class PlaygroundService implements Playground {

    private static final int IDENTIFICATION_GOAL = 80;
    private static final int TARGET_K = 3;

    private record Fields(SortedSet<String> all, SortedSet<String> sensitive, long records) { }

    private final ScenarioCatalog catalog;
    private final AnalyzeText analyzer;
    private final BuildDetectionEngine engines;
    private final AssessRisk risk;
    private final AuditTrail audit;
    private final List<DocumentFormat> formats;

    public PlaygroundService(ScenarioCatalog catalog, AnalyzeText analyzer, BuildDetectionEngine engines, AssessRisk risk, AuditTrail audit, List<DocumentFormat> formats) {
        this.catalog = catalog;
        this.analyzer = analyzer;
        this.engines = engines;
        this.risk = risk;
        this.audit = audit;
        this.formats = formats;
    }

    @Override public List<Scenario> scenarios() { return catalog.scenarios(); }

    @Override
    public Opened open(CurrentUser user, String id) {
        Scenario scenario = scenario(id);
        String content = content(scenario);
        Fields fields = fields(scenario, content);
        List<ExposedData> groups = scale(analyzer.protectWith(user, content, scenario.format(), new PolicyEngine(List.of()), scenario.purpose(),
                scenario.exposure(), false).groups(), scenario, fields.records());
        return new Opened(scenario, content, List.copyOf(fields.all()), feedback(groups, scenario), risk.evaluate(groups, scenario.simulatedRecords(), scenario.exposure()));
    }

    @Override
    public Result evaluate(CurrentUser user, String id, List<String> identifiedFields, Map<DataType, ProtectionTechnique> choices) {
        Scenario scenario = scenario(id);
        if (!scenario.techniques().containsAll(choices.values().stream().filter(t -> t != ProtectionTechnique.NONE).toList())) {
            throw DataShieldException.invalid("TECHNIQUE_NOT_AVAILABLE", "A technique is not available in this scenario");
        }
        String content = content(scenario);
        Fields fields = fields(scenario, content);
        ProtectedText text = analyzer.protectWith(user, content, scenario.format(), policies(choices), scenario.purpose(), scenario.exposure(), false);
        List<ExposedData> groups = scale(text.groups(), scenario, fields.records());
        RiskAssessor.Assessment assessment = risk.evaluate(groups, scenario.simulatedRecords(), scenario.exposure());
        List<Feedback> feedback = feedback(groups, scenario);
        Identification identification = identify(fields, identifiedFields);
        KAnonymity.Report before = kAnonymity(scenario, content);
        KAnonymity.Report after = kAnonymity(scenario, text.content());
        boolean reached = assessment.residualScore() <= scenario.targetRisk();
        boolean solved = reached && identification.score() >= IDENTIFICATION_GOAL && feedback.stream().allMatch(Feedback::acceptable) && (after == null || after.satisfied());
        audit.record(AuditTrail.Entry.success(user, "SCENARIO_EVALUATED").measured(text.findings(), 0)
                .with(Map.of("scenario", id, "residual", String.valueOf(assessment.residualScore()), "solved", String.valueOf(solved))));
        return new Result(identification, feedback, assessment, text.content(), text.changes(), text.encryptionKeyId(), before, after, reached, solved);
    }

    @Override public List<Sample> samples() { return catalog.samples(); }

    @Override public byte[] sample(String name) { return catalog.sample(name); }

    private Scenario scenario(String id) {
        return catalog.scenarios().stream().filter(s -> s.id().equals(id)).findFirst().orElseThrow(() -> DataShieldException.notFound("Scenario"));
    }

    private String content(Scenario scenario) { return new String(catalog.sample(scenario.sample()), StandardCharsets.UTF_8); }

    /** Each choice becomes an ephemeral policy, so the laboratory goes through the real policy engine. */
    private static PolicyEngine policies(Map<DataType, ProtectionTechnique> choices) {
        return new PolicyEngine(choices.entrySet().stream().map(e -> new ProtectionPolicy(new UUID(0, e.getKey().ordinal()), "lab", "lab", e.getValue().name(), null, 1, 1,
                ProtectionPolicy.Status.ACTIVE, new PolicyDefinition(PolicyDefinition.Logic.ALL,
                List.of(new Condition(Condition.Attribute.DATA_TYPE, Condition.Operator.EQUALS, List.of(e.getKey().name()))),
                new PolicyDefinition.Action(e.getValue(), 2)), Instant.EPOCH, Instant.EPOCH, 0)).toList());
    }

    /** The sample has a few rows; occurrences are projected to the fictitious size of the data set. */
    private static List<ExposedData> scale(List<ExposedData> groups, Scenario scenario, long sampleRecords) {
        double factor = Math.max(1, (double) scenario.simulatedRecords() / Math.max(1, sampleRecords));
        return groups.stream().map(g -> new ExposedData(g.type(), g.level(), (int) Math.min(Integer.MAX_VALUE, Math.round(g.occurrences() * factor)), g.technique())).toList();
    }

    private List<Feedback> feedback(List<ExposedData> groups, Scenario scenario) {
        return groups.stream().map(g -> Feedback.of(g.type(), g.level(), g.technique(), g.occurrences(), scenario, risk.model())).toList();
    }

    private Fields fields(Scenario scenario, String content) {
        DetectionEngine engine = engines.nativeEngine();
        SortedSet<String> all = new TreeSet<>();
        SortedSet<String> sensitive = new TreeSet<>();
        long[] records = {0};
        DocumentFormat format = formats.stream().filter(f -> f.format() == scenario.format()).findFirst().orElseThrow();
        try {
            format.read(new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8)), new DocumentFormat.Visitor() {
                @Override public void record() { records[0]++; }
                @Override public void unit(ScanUnit unit) {
                    ScanUnit.Field field = unit.field();
                    if (field == null) return;
                    all.add(field.name());
                    if (!engine.scan(unit).isEmpty()) sensitive.add(field.name());
                }
            });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return new Fields(all, sensitive, records[0]);
    }

    /** Balanced between finding everything and not marking harmless fields (F1 score). */
    private static Identification identify(Fields fields, List<String> chosen) {
        Set<String> selected = new TreeSet<>(chosen);
        selected.retainAll(fields.all());
        List<String> correct = selected.stream().filter(fields.sensitive()::contains).toList();
        List<String> unexpected = selected.stream().filter(f -> !fields.sensitive().contains(f)).toList();
        List<String> missed = fields.sensitive().stream().filter(f -> !selected.contains(f)).toList();
        int score = correct.isEmpty() ? 0 : (int) Math.round(200.0 * correct.size() / (2 * correct.size() + unexpected.size() + missed.size()));
        return new Identification(score, correct, missed, unexpected);
    }

    /** The CSV samples of the catalogue have no quoted separators. */
    private static KAnonymity.Report kAnonymity(Scenario scenario, String csv) {
        if (scenario.quasiIdentifiers().isEmpty()) return null;
        List<String> lines = csv.lines().toList();
        String[] headers = lines.getFirst().split(",", -1);
        List<Map<String, String>> rows = lines.stream().skip(1).filter(l -> !l.isBlank()).map(line -> {
            String[] cells = line.split(",", -1);
            Map<String, String> row = new HashMap<>();
            for (int i = 0; i < headers.length; i++) row.put(headers[i], i < cells.length ? cells[i] : "");
            return row;
        }).toList();
        return KAnonymity.assess(rows, scenario.quasiIdentifiers(), TARGET_K);
    }
}
