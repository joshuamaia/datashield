package br.com.joshuamaia.datashield.reporting.application.usecases;

import br.com.joshuamaia.datashield.audit.application.ports.in.ConsultAudit;
import br.com.joshuamaia.datashield.audit.domain.AuditEvent;
import br.com.joshuamaia.datashield.compliance.application.ports.in.ManageCompliance;
import br.com.joshuamaia.datashield.compliance.domain.ComplianceAssessment;
import br.com.joshuamaia.datashield.processing.application.ports.in.AnalyzeText;
import br.com.joshuamaia.datashield.processing.domain.Analysis;
import br.com.joshuamaia.datashield.reporting.application.ports.in.Reports;
import br.com.joshuamaia.datashield.reporting.application.ports.out.*;
import br.com.joshuamaia.datashield.reporting.domain.*;
import br.com.joshuamaia.datashield.reporting.domain.ReportDocument.Section;
import br.com.joshuamaia.datashield.reporting.domain.ReportMetadata.*;
import br.com.joshuamaia.datashield.shared.application.*;
import br.com.joshuamaia.datashield.shared.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.util.*;
import java.util.function.Function;

@Service
@Transactional
public class ReportService implements Reports {

    private static final int CONSOLIDATED_DAYS = 90;

    private final DashboardQuery dashboards;
    private final ReportRepository repository;
    private final AnalyzeText analyses;
    private final ManageCompliance compliance;
    private final ConsultAudit auditEvents;
    private final AuditTrail audit;
    private final Clock clock;
    private final Map<Format, ReportRenderer> renderers = new EnumMap<>(Format.class);

    public ReportService(DashboardQuery dashboards, ReportRepository repository, AnalyzeText analyses, ManageCompliance compliance,
                         ConsultAudit auditEvents, AuditTrail audit, Clock clock, List<ReportRenderer> renderers) {
        this.dashboards = dashboards;
        this.repository = repository;
        this.analyses = analyses;
        this.compliance = compliance;
        this.auditEvents = auditEvents;
        this.audit = audit;
        this.clock = clock;
        renderers.forEach(r -> this.renderers.put(r.format(), r));
    }

    @Override @Transactional(readOnly = true)
    public Dashboard dashboard(CurrentUser user, int days, boolean allUsers) {
        boolean everyone = allUsers && user.hasAny(Roles.ADMIN, Roles.AUDITOR);
        return dashboards.load(everyone ? null : user.id(), clock.instant().minus(Duration.ofDays(Math.clamp(days, 1, 365))));
    }

    @Override
    public ReportMetadata create(CurrentUser user, Type type, Format format, boolean english, Map<String, String> parameters) {
        ReportMetadata draft = new ReportMetadata(null, user.id(), type, format, english, title(type, english), parameters, clock.instant());
        build(user, draft); // refuses reports whose sources do not exist or belong to someone else
        ReportMetadata saved = repository.save(draft);
        audit.record(AuditTrail.Entry.success(user, "REPORT_CREATED").processing(saved.id()).with(Map.of("type", type.name(), "format", format.name())));
        return saved;
    }

    @Override @Transactional(readOnly = true)
    public PageResult<ReportMetadata> list(CurrentUser user, int page, int size) { return repository.findByOwner(user.id(), page, size); }

    @Override
    public File download(CurrentUser user, UUID id) {
        ReportMetadata report = repository.findByIdAndOwner(id, user.id()).orElseThrow(() -> DataShieldException.notFound("Report"));
        byte[] content = renderers.get(report.format()).render(build(user, report));
        audit.record(AuditTrail.Entry.success(user, "REPORT_DOWNLOADED").processing(id));
        return new File(fileName(report.type().name(), report.format()), report.format(), content);
    }

    @Override
    public File exportAudit(CurrentUser user, ConsultAudit.Filter filter, Format format, boolean english) {
        List<List<String>> rows = auditEvents.export(user, filter, format.name()).stream().map(ReportService::row).toList();
        Section section = new Section(english ? "Events" : "Eventos", english
                ? List.of("Seq", "Date (UTC)", "User", "Operation", "Outcome", "Correlation ID", "Processing ID", "Policies", "Findings", "Duration (ms)", "Metadata", "Hash")
                : List.of("Seq", "Data (UTC)", "Usuário", "Operação", "Resultado", "Correlation ID", "Processamento", "Políticas", "Ocorrências", "Duração (ms)", "Metadados", "Hash"), rows);
        ReportDocument document = new ReportDocument(english ? "Audit trail" : "Trilha de auditoria", clock.instant(), english
                ? "The hash chain reveals changes to stored events; it does not make the history inviolable."
                : "A cadeia de hashes revela alterações nos eventos armazenados; ela não torna o histórico inviolável.", List.of(section));
        return new File(fileName("AUDIT", format), format, renderers.get(format).render(document));
    }

    private static List<String> row(AuditEvent e) {
        return texts(e.sequence(), e.occurredAt(), e.username(), e.operation(), e.outcome(), e.correlationId(), e.processingId(), e.policyVersion(),
                e.occurrences(), e.durationMs(), e.metadata(), e.hash());
    }

    private ReportDocument build(CurrentUser user, ReportMetadata r) {
        boolean en = r.english();
        List<Section> sections = switch (r.type()) {
            case CONSOLIDATED -> consolidated(user, en);
            case ANALYSIS -> analysis(analyses.get(user, parameter(r, "analysisId")), en);
            case COMPARISON -> comparison(analyses.get(user, parameter(r, "analysisId")), analyses.get(user, parameter(r, "otherAnalysisId")), en);
            case COMPLIANCE -> gaps(r.parameters().containsKey("assessmentId") ? compliance.get(parameter(r, "assessmentId")) : latestAssessment(), en);
        };
        return new ReportDocument(r.title(), clock.instant(), en
                ? "Educational heuristic indicators. This report is not a certification of security or of legal compliance."
                : "Indicadores heurísticos educacionais. Este relatório não certifica segurança nem conformidade jurídica.", sections);
    }

    private ComplianceAssessment latestAssessment() {
        return compliance.history(0, 1).items().stream().findFirst().orElseThrow(() -> DataShieldException.notFound("Assessment"));
    }

    private List<Section> consolidated(CurrentUser user, boolean en) {
        Dashboard d = dashboard(user, CONSOLIDATED_DAYS, true);
        Dashboard.Totals t = d.totals();
        return List.of(
                new Section(en ? "Totals (last 90 days)" : "Totais (últimos 90 dias)", indicator(en), List.of(
                        texts(en ? "Analyses" : "Análises", t.analyses()), texts(en ? "Findings" : "Ocorrências", t.findings()),
                        texts(en ? "Protected" : "Protegidas", t.protectedCount()), texts(en ? "Records" : "Registros", t.records()),
                        texts(en ? "Average initial risk" : "Risco inicial médio", t.averageInitialRisk()),
                        texts(en ? "Average residual risk" : "Risco residual médio", t.averageResidualRisk()))),
                counts(en ? "By data type" : "Por tipo de dado", d.byType(), en), counts(en ? "By classification" : "Por classificação", d.byLevel(), en),
                counts(en ? "Techniques applied" : "Técnicas aplicadas", d.techniques(), en),
                new Section(en ? "Recent analyses" : "Análises recentes", en ? List.of("Date (UTC)", "Label", "Level", "Findings", "Initial risk", "Residual risk")
                        : List.of("Data (UTC)", "Rótulo", "Nível", "Ocorrências", "Risco inicial", "Risco residual"),
                        d.recent().stream().map(r -> texts(r.createdAt(), r.label(), r.level(), r.findings(), r.initialRisk(), r.residualRisk())).toList()));
    }

    private static List<Section> analysis(Analysis a, boolean en) {
        return List.of(new Section(en ? "Analysis" : "Análise", indicator(en), List.of(
                        texts("ID", a.id()), texts(en ? "Label" : "Rótulo", a.label()), texts(en ? "Format" : "Formato", a.format()), texts(en ? "Records" : "Registros", a.records()),
                        texts(en ? "Level" : "Nível", a.level()), texts(en ? "Justification" : "Justificativa", en ? a.justification().en() : a.justification().pt()),
                        texts(en ? "Findings" : "Ocorrências", a.summary().total()), texts(en ? "Confirmed by validation" : "Confirmadas por validação", a.summary().confirmed()),
                        texts(en ? "Possible (heuristic)" : "Possíveis (heurística)", a.summary().possible()), texts(en ? "Protected" : "Protegidas", a.summary().protectedCount()),
                        texts(en ? "Initial risk" : "Risco inicial", a.summary().initialRisk()), texts(en ? "Residual risk" : "Risco residual", a.summary().residualRisk()))),
                counts(en ? "By data type" : "Por tipo de dado", counts(a.summary().byType()), en),
                counts(en ? "Techniques applied" : "Técnicas aplicadas", counts(a.summary().techniques()), en));
    }

    private static List<Section> comparison(Analysis a, Analysis b, boolean en) {
        List<String> columns = en ? List.of("Indicator", "A", "B", "Difference") : List.of("Indicador", "A", "B", "Diferença");
        Function<Analysis, Map<DataType, Integer>> types = x -> x.summary().byType();
        SortedSet<DataType> all = new TreeSet<>(types.apply(a).keySet());
        all.addAll(types.apply(b).keySet());
        return List.of(new Section(en ? "Comparison" : "Comparação", columns, List.of(
                        texts(en ? "Label" : "Rótulo", a.label(), b.label(), ""), texts(en ? "Level" : "Nível", a.level(), b.level(), ""),
                        difference(en ? "Records" : "Registros", a.records(), b.records()), difference(en ? "Findings" : "Ocorrências", a.summary().total(), b.summary().total()),
                        difference(en ? "Protected" : "Protegidas", a.summary().protectedCount(), b.summary().protectedCount()),
                        difference(en ? "Initial risk" : "Risco inicial", a.summary().initialRisk(), b.summary().initialRisk()),
                        difference(en ? "Residual risk" : "Risco residual", a.summary().residualRisk(), b.summary().residualRisk()))),
                new Section(en ? "By data type" : "Por tipo de dado", columns, all.stream()
                        .map(t -> difference(t.name(), types.apply(a).getOrDefault(t, 0), types.apply(b).getOrDefault(t, 0))).toList()));
    }

    private static List<Section> gaps(ComplianceAssessment a, boolean en) {
        Function<LocalizedText, String> text = t -> en ? t.en() : t.pt();
        return List.of(new Section(en ? "Assessment" : "Avaliação", indicator(en), List.of(texts(en ? "Date (UTC)" : "Data (UTC)", a.createdAt()),
                        texts(en ? "Checklist adherence" : "Aderência ao checklist", a.score() + "%"), texts(en ? "Gaps" : "Lacunas", a.gaps().size()))),
                new Section(en ? "Gaps" : "Lacunas", en ? List.of("Control", "Title", "Verification", "Status", "Recommendation") : List.of("Controle", "Título", "Verificação", "Status", "Recomendação"),
                        a.gaps().stream().map(r -> texts(r.code(), text.apply(r.title()), r.automatic() ? (en ? "Automatic" : "Automática") : (en ? "Declared" : "Declarada"),
                                r.status(), text.apply(r.recommendation()))).toList()));
    }

    private static List<String> indicator(boolean en) { return en ? List.of("Indicator", "Value") : List.of("Indicador", "Valor"); }

    private static Section counts(String heading, List<Dashboard.Count> counts, boolean en) {
        return new Section(heading, en ? List.of("Item", "Count") : List.of("Item", "Quantidade"), counts.stream().map(c -> texts(c.key(), c.count())).toList());
    }

    private static List<Dashboard.Count> counts(Map<? extends Enum<?>, Integer> values) {
        return values.entrySet().stream().map(e -> new Dashboard.Count(e.getKey().name(), e.getValue())).sorted(Comparator.comparingLong(Dashboard.Count::count).reversed()).toList();
    }

    private static List<String> difference(String name, long a, long b) { return texts(name, a, b, (b > a ? "+" : "") + (b - a)); }

    private static List<String> texts(Object... values) { return Arrays.stream(values).map(v -> v == null ? "" : v.toString()).toList(); }

    private static UUID parameter(ReportMetadata r, String name) {
        try {
            return UUID.fromString(String.valueOf(r.parameters().get(name)));
        } catch (IllegalArgumentException e) {
            throw DataShieldException.invalid("INVALID_REPORT_PARAMETER", "Parameter " + name + " must be a valid identifier");
        }
    }

    private static String title(Type type, boolean en) {
        return switch (type) {
            case CONSOLIDATED -> en ? "Consolidated security report" : "Relatório consolidado de segurança";
            case ANALYSIS -> en ? "Analysis report" : "Relatório de análise";
            case COMPARISON -> en ? "Comparison of analyses" : "Comparação de análises";
            case COMPLIANCE -> en ? "Privacy gap report" : "Relatório de lacunas de privacidade";
        };
    }

    private String fileName(String type, Format format) {
        return "datashield-" + type.toLowerCase(Locale.ROOT) + "-" + clock.instant().toString().substring(0, 10) + "." + format.name().toLowerCase(Locale.ROOT);
    }
}
