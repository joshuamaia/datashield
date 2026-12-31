package br.com.joshuamaia.datashield;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.JsonNode;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Policies, audit, compliance, risk, reports and dashboard. */
class GovernanceIT extends IntegrationTest {

    private static Map<String, Object> policy(String name, int priority, String type, String technique) {
        return Map.of("name", name, "priority", priority, "definition", Map.of("logic", "ALL", "conditions",
                List.of(Map.of("attribute", "DATA_TYPE", "operator", "EQUALS", "values", List.of(type))), "action", Map.of("technique", technique, "generalizationLevel", 1)));
    }

    private static Map<String, Object> with(Map<String, Object> map, String key, Object value) {
        Map<String, Object> copy = new java.util.HashMap<>(map);
        copy.put(key, value);
        return copy;
    }

    @Test void policyLifecycleKeepsEveryVersion() throws Exception {
        JsonNode created = read(postAs(ANALYST, "/policies", policy("Ciclo", 10, "URL", "MASK_PARTIAL")).andExpect(status().isCreated()));
        assertThat(created.at("/status").asString()).isEqualTo("DRAFT");
        String path = "/policies/" + created.at("/id").asString();
        Map<String, Object> change = with(policy("Ciclo 2", 20, "URL", "SUPPRESS"), "lockVersion", created.at("/lockVersion").asLong());
        send(put(API + path), OTHER_ANALYST, change).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("NOT_RESOURCE_OWNER"));
        send(put(API + path), ANALYST, change).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(2));
        send(put(API + path), ANALYST, change).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CONCURRENT_UPDATE"));
        getAs(VIEWER, path + "/versions").andExpect(jsonPath("$.length()").value(2)).andExpect(jsonPath("$[1].definition.action.technique").value("MASK_PARTIAL"));
        postAs(OTHER_ANALYST, path + "/duplicate", null).andExpect(status().isCreated()).andExpect(jsonPath("$.owner").value("other")).andExpect(jsonPath("$.status").value("DRAFT"));
        postAs(ADMIN, path + "/activate", null).andExpect(jsonPath("$.status").value("ACTIVE"));
        postAs(ANALYST, path + "/simulate", Map.of("dataType", "URL", "classification", "PUBLIC", "confidence", 90)).andExpect(jsonPath("$.matches").value(true)).andExpect(jsonPath("$.winner.name").value("Ciclo 2"));
        postAs(ANALYST, path + "/simulate", Map.of("dataType", "CPF", "classification", "RESTRICTED", "confidence", 90)).andExpect(jsonPath("$.matches").value(false)).andExpect(jsonPath("$.winner.name").value("Restricted CPF"));
        postAs(ANALYST, path + "/deactivate", null).andExpect(jsonPath("$.status").value("INACTIVE"));
    }

    @Test void conflictsImportAndExport() throws Exception {
        JsonNode rival = read(postAs(ANALYST, "/policies", policy("Rival", 1, "CPF", "TOKENIZE")));
        String path = "/policies/" + rival.at("/id").asString();
        postAs(ANALYST, path + "/activate", null);
        JsonNode conflicts = read(getAs(VIEWER, "/policies/conflicts").andExpect(status().isOk()));
        assertThat(conflicts.valueStream().anyMatch(c -> c.at("/loser/name").asString().equals("Rival") && c.at("/winner/name").asString().equals("Restricted CPF"))).isTrue();
        postAs(ANALYST, path + "/deactivate", null);
        String exported = getAs(ANALYST, "/policies/export").andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode imported = read(postAs(ANALYST, "/policies/import", exported).andExpect(status().isCreated()));
        assertThat(imported.valueStream()).allMatch(p -> p.at("/status").asString().equals("DRAFT"));
        postAs(ANALYST, "/policies", policy("x", 1, "NOPE", "TOKENIZE")).andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("INVALID_CONDITION"));
        postAs(ANALYST, "/policies", policy("x", 1, "CPF", "EXECUTE")).andExpect(status().isBadRequest());
    }

    @Test void auditCannotBeChangedByTheApplicationNorSilentlyByTheOwner() throws Exception {
        for (int i = 0; i < 3; i++) postAs(ANALYST, "/crypto/hash", Map.of("content", "x")).andExpect(status().isOk());
        getAs(AUDITOR, "/audit/verification").andExpect(jsonPath("$.valid").value(true));
        for (String sql : List.of("update audit_event set username = 'x'", "delete from audit_event", "truncate audit_event")) {
            assertThatThrownBy(() -> appDatabase.sql(sql).update()).hasStackTraceContaining("permission denied");
            assertThatThrownBy(() -> ownerDatabase().sql(sql).update()).hasStackTraceContaining("append-only");
        }
        JdbcClient owner = ownerDatabase();
        long target = owner.sql("select max(sequence_number) - 1 from audit_event").query(Long.class).single();
        String original = owner.sql("select username from audit_event where sequence_number = ?").param(target).query(String.class).single();
        owner.sql("alter table audit_event disable trigger user").update();
        try {
            owner.sql("update audit_event set username = 'forged' where sequence_number = ?").param(target).update();
            getAs(AUDITOR, "/audit/verification").andExpect(jsonPath("$.valid").value(false)).andExpect(jsonPath("$.brokenAt").value(target)).andExpect(jsonPath("$.problem").value("CONTENT_CHANGED"));
        } finally {
            owner.sql("update audit_event set username = ? where sequence_number = ?").params(original, target).update();
            owner.sql("alter table audit_event enable trigger user").update();
        }
        getAs(AUDITOR, "/audit/verification").andExpect(jsonPath("$.valid").value(true));
    }

    @Test void concurrentEventsKeepASingleChain() throws Exception {
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(8)) {
            var calls = java.util.stream.IntStream.range(0, 60).<java.util.concurrent.Callable<Integer>>mapToObj(i -> () ->
                    postAs(ANALYST, "/crypto/hash", Map.of("content", "x" + i)).andReturn().getResponse().getStatus()).toList();
            for (var result : pool.invokeAll(calls)) assertThat(result.get()).isEqualTo(200);
        }
        getAs(AUDITOR, "/audit/verification").andExpect(jsonPath("$.valid").value(true));
    }

    @Test void auditIsSearchableAndExportable() throws Exception {
        postAs(user("s", "search_user", "VIEWER"), "/audit/sessions", Map.of("event", "LOGIN")).andExpect(status().isNoContent());
        getAs(AUDITOR, "/audit?text=search_user&operation=SESSION_LOGIN&size=5").andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.items[0].correlationId").isNotEmpty());
        getAs(AUDITOR, "/audit?text=%25").andExpect(jsonPath("$.total").value(0));
        getAs(AUDITOR, "/audit?from=2999-01-01T00:00:00Z").andExpect(jsonPath("$.total").value(0));
        assertThat(getAs(AUDITOR, "/audit/export?as=CSV&english=true").andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).contains("Correlation ID").contains("search_user");
        assertThat(getAs(AUDITOR, "/audit/export?as=PDF").andReturn().getResponse().getContentAsByteArray()).startsWith("%PDF".getBytes());
        assertThat(read(getAs(AUDITOR, "/audit/export?as=JSON")).at("/sections/0/rows").size()).isPositive();
    }

    @Test void complianceSeparatesAutomaticFromDeclared() throws Exception {
        JsonNode controls = read(getAs(VIEWER, "/compliance/controls").andExpect(status().isOk()));
        Map<String, JsonNode> byCode = controls.valueStream().collect(java.util.stream.Collectors.toMap(c -> c.at("/code").asString(), c -> c));
        assertThat(byCode.get("ACC-02").at("/status").asString()).isEqualTo("IMPLEMENTED");
        assertThat(byCode.get("SEC-01").at("/status").asString()).isEqualTo("PARTIAL"); // development keys
        assertThat(byCode.get("TRA-01").at("/automatic").asBoolean()).isFalse();
        send(put(API + "/compliance/controls/ACC-02"), ANALYST, Map.of("enabled", true, "status", "IMPLEMENTED")).andExpect(status().isConflict());
        send(put(API + "/compliance/controls/TRA-01"), ANALYST, Map.of("enabled", true, "status", "IMPLEMENTED", "evidence", "Aviso publicado")).andExpect(jsonPath("$.evidence").value("Aviso publicado"));
        JsonNode assessment = read(postAs(ANALYST, "/compliance/assessments", null).andExpect(status().isCreated()));
        assertThat(assessment.at("/score").asInt()).isBetween(1, 99);
        String report = read(postAs(ANALYST, "/reports", Map.of("type", "COMPLIANCE", "format", "CSV", "assessmentId", assessment.at("/id").asString())).andExpect(status().isCreated())).at("/id").asString();
        assertThat(getAs(ANALYST, "/reports/" + report + "/download").andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).contains("SEC-01").doesNotContain("TRA-01");
    }

    @Test void riskIsStoredForItsOwner() throws Exception {
        postAs(ANALYST, "/risks/assess", Map.of("records", 100, "exposure", "PUBLIC", "data", List.of(Map.of("type", "CPF", "level", "RESTRICTED", "occurrences", 100, "technique", "MASK_FULL"))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.assessment.initialLevel").value("CRITICAL")).andExpect(jsonPath("$.assessment.residualLevel").value("LOW")).andExpect(jsonPath("$.notice.en").isNotEmpty());
        getAs(ANALYST, "/risks").andExpect(jsonPath("$.items[0].assessment.factors.length()").value(6));
        getAs(OTHER_ANALYST, "/risks").andExpect(jsonPath("$.total").value(0));
    }

    @Test void dashboardAndReportsComeFromStoredAnalyses() throws Exception {
        var who = user("dash-user", "dash", "SECURITY_ANALYST");
        getAs(who, "/dashboard").andExpect(jsonPath("$.totals.analyses").value(0)).andExpect(jsonPath("$.totals.averageInitialRisk").doesNotExist());
        String a = read(postAs(who, "/scans", Map.of("text", "cpf 123.456.789-09 e maria@example.com"))).at("/analysis/id").asString();
        String b = read(postAs(who, "/scans", Map.of("text", "CEP 58000-000"))).at("/analysis/id").asString();
        getAs(who, "/dashboard?days=7").andExpect(jsonPath("$.totals.analyses").value(2)).andExpect(jsonPath("$.totals.findings").value(3)).andExpect(jsonPath("$.byType.length()").value(3))
                .andExpect(jsonPath("$.timeline.length()").value(1)).andExpect(jsonPath("$.recent[0].findings").value(1));
        assertThat(read(getAs(AUDITOR, "/dashboard?allUsers=true")).at("/totals/analyses").asInt()).isGreaterThanOrEqualTo(2);
        getAs(OTHER_ANALYST, "/dashboard?allUsers=true").andExpect(jsonPath("$.totals.analyses").value(read(getAs(OTHER_ANALYST, "/dashboard")).at("/totals/analyses").asInt()));
        for (String format : List.of("PDF", "CSV", "JSON")) {
            for (Map<String, Object> request : List.<Map<String, Object>>of(Map.of("type", "CONSOLIDATED"), Map.of("type", "ANALYSIS", "analysisId", a), Map.of("type", "COMPARISON", "analysisId", a, "otherAnalysisId", b, "english", true))) {
                String id = read(postAs(who, "/reports", with(request, "format", format)).andExpect(status().isCreated())).at("/id").asString();
                getAs(who, "/reports/" + id + "/download").andExpect(status().isOk());
                getAs(OTHER_ANALYST, "/reports/" + id + "/download").andExpect(status().isNotFound());
            }
        }
        postAs(OTHER_ANALYST, "/reports", Map.of("type", "ANALYSIS", "format", "PDF", "analysisId", a)).andExpect(status().isNotFound());
        postAs(who, "/reports", Map.of("type", "ANALYSIS", "format", "PDF")).andExpect(status().isUnprocessableContent());
    }

    @Test void classificationMatrixIsConfigurable() throws Exception {
        postAs(VIEWER, "/classifications", Map.of("dataTypes", List.of("PERSON_NAME", "EMAIL", "PHONE", "CEP"))).andExpect(jsonPath("$.level").value("RESTRICTED")).andExpect(jsonPath("$.items[3].level").value("INTERNAL"));
        send(put(API + "/classifications/matrix/URL"), ANALYST, Map.of("level", "INTERNAL", "justification", "Endereços internos")).andExpect(jsonPath("$.updatedBy").value("analyst"));
        postAs(ANALYST, "/scans", Map.of("text", "https://example.com/x")).andExpect(jsonPath("$.analysis.level").value("INTERNAL"));
        send(put(API + "/classifications/matrix/URL"), ANALYST, Map.of("level", "PUBLIC", "justification", "Endereço de recurso"));
    }

    @Test void preferencesBelongToTheUser() throws Exception {
        getAs(VIEWER, "/preferences").andExpect(status().isNoContent());
        send(put(API + "/preferences"), VIEWER, Map.of("theme", "LIGHT", "language", "EN_US")).andExpect(status().isOk());
        getAs(VIEWER, "/preferences").andExpect(jsonPath("$.language").value("EN_US"));
        getAs(ADMIN, "/preferences").andExpect(status().isNoContent());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            customer-exposure       | {"PERSON_NAME":"SYNTHETIC","CPF":"MASK_FULL","EMAIL":"SUPPRESS","PHONE":"SUPPRESS","BIRTH_DATE":"SUPPRESS","AGE":"SUPPRESS","CEP":"SUPPRESS","DEMOGRAPHIC_ATTRIBUTE":"SUPPRESS"}
            financial-protection    | {"PERSON_NAME":"MASK_FULL","CREDIT_CARD":"TOKENIZE","PIX_KEY":"ENCRYPT_AES_GCM","FINANCIAL_DATA":"MASK_FULL","IP_ADDRESS":"MASK_FULL"}
            secrets-in-config       | {"CREDENTIAL":"SUPPRESS","API_KEY":"SUPPRESS","ACCESS_TOKEN":"SUPPRESS","JWT":"SUPPRESS","EMAIL":"SUPPRESS","IP_ADDRESS":"SUPPRESS","URL":"SUPPRESS"}
            healthcare-privacy      | {"PERSON_NAME":"SYNTHETIC","CPF":"SUPPRESS","BIRTH_DATE":"SUPPRESS","PHONE":"SUPPRESS","HEALTH_DATA":"SUPPRESS"}
            analytics-anonymization | {"PERSON_NAME":"SUPPRESS","EMAIL":"SUPPRESS","AGE":"GENERALIZE","CEP":"GENERALIZE","DEMOGRAPHIC_ATTRIBUTE":"GENERALIZE"}
            breach-prevention       | {"PERSON_NAME":"SYNTHETIC","CPF":"MASK_FULL","CNPJ":"MASK_FULL","EMAIL":"SUPPRESS","PHONE":"SUPPRESS","CREDIT_CARD":"SUPPRESS","FINANCIAL_DATA":"SUPPRESS","HEALTH_DATA":"SUPPRESS","CREDENTIAL":"SUPPRESS","IP_ADDRESS":"SUPPRESS","URL":"SUPPRESS","ADDRESS":"SUPPRESS"}
            """)
    void everyScenarioStartsExposedAndCanBeSolved(String id, String choices) throws Exception {
        JsonNode opened = read(getAs(VIEWER, "/scenarios/" + id).andExpect(status().isOk()));
        int target = opened.at("/scenario/targetRisk").asInt();
        assertThat(opened.at("/risk/initialScore").asInt()).isGreaterThan(target);
        JsonNode nothing = read(postAs(VIEWER, "/scenarios/" + id + "/evaluate", "{\"identifiedFields\":[],\"choices\":{}}").andExpect(status().isOk()));
        assertThat(nothing.at("/solved").asBoolean()).isFalse();
        assertThat(nothing.at("/identification/score").asInt()).isZero();
        String fields = json.writeValueAsString(nothing.at("/identification/missed"));
        JsonNode result = read(postAs(VIEWER, "/scenarios/" + id + "/evaluate", "{\"identifiedFields\":" + fields + ",\"choices\":" + choices + "}").andExpect(status().isOk()));
        assertThat(result.at("/risk/residualScore").asInt()).as("%s feedback %s kAfter %s", id, result.at("/feedback"), result.at("/kAfter")).isLessThanOrEqualTo(target);
        assertThat(result.at("/solved").asBoolean()).as("%s %s %s", id, result.at("/feedback"), result.at("/kAfter")).isTrue();
    }

    @Test void scenarioRefusesUnavailableTechnique() throws Exception {
        postAs(VIEWER, "/scenarios/customer-exposure/evaluate", "{\"identifiedFields\":[],\"choices\":{\"CPF\":\"ENCRYPT_AES_GCM\"}}").andExpect(status().isUnprocessableContent());
        getAs(VIEWER, "/scenarios/nope").andExpect(status().isNotFound());
    }

    @ParameterizedTest @ValueSource(strings = {"customers.csv", "financial-data.json", "healthcare.xml", "employees.xlsx", "application-config.txt", "mixed-sensitive-data.csv"})
    void samplesAreAvailable(String name) throws Exception {
        assertThat(getAs(VIEWER, "/samples/" + name).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray()).isNotEmpty();
    }

    @Test void onlyCataloguedSamplesAreServed() throws Exception { getAs(VIEWER, "/samples/application.yml").andExpect(status().isNotFound()); }
}
