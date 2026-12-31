package br.com.joshuamaia.datashield.processing;

import br.com.joshuamaia.datashield.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(OutputCaptureExtension.class)
class ScanIT extends IntegrationTest {

    private static final List<String> SENSITIVE = List.of("987.654.321-00", "98765432100", "zuleica.synthetic@example.com", "Zuleica Synthetic", "Synthetic-Secret-77", "(83) 98765-4321");
    private static final String TEXT = """
            nome: Zuleica Synthetic
            cpf: 987.654.321-00
            contato zuleica.synthetic@example.com ou (83) 98765-4321
            db.password=Synthetic-Secret-77
            """;

    private JsonNode scan(String text) throws Exception { return read(postAs(ANALYST, "/scans", Map.of("text", text, "label", "teste")).andExpect(status().isCreated())); }

    @Test void reportsPositionConfidenceAndRecommendation() throws Exception {
        JsonNode report = scan(TEXT);
        assertThat(report.at("/analysis/summary/total").asInt()).isEqualTo(5);
        assertThat(report.at("/analysis/level").asString()).isEqualTo("RESTRICTED");
        JsonNode cpf = report.at("/findings/1");
        assertThat(cpf.at("/type").asString()).isEqualTo("CPF");
        assertThat(cpf.at("/line").asInt()).isEqualTo(2);
        assertThat(cpf.at("/column").asInt()).isEqualTo(6);
        assertThat(cpf.at("/maskedValue").asString()).isEqualTo("***.***.321-**");
        assertThat(cpf.at("/confirmed").asBoolean()).isTrue();
        assertThat(cpf.at("/justification/pt").asString()).isNotBlank();
        assertThat(cpf.at("/recommended").asString()).isEqualTo("MASK_FULL");
        assertThat(report.at("/risk/initialScore").asInt()).isPositive();
    }

    @Test void sensitiveValuesReachNeitherTheResponseNorTheDatabaseNorTheLogs(CapturedOutput output) throws Exception {
        String response = json.writeValueAsString(scan(TEXT));
        postAs(ANALYST, "/scans", Map.of("text", TEXT, "label", "lista de zuleica.synthetic@example.com 987.654.321-00.txt")).andExpect(status().isCreated());
        postAs(ANALYST, "/protection/text", Map.of("text", TEXT)).andExpect(status().isOk());
        postAs(ANALYST, "/scans", Map.of("text", "{\"cpf\": \"987.654.321-00\", broken", "format", "JSON")).andExpect(status().isUnprocessableContent());
        StringBuilder database = new StringBuilder();
        for (String table : ownerDatabase().sql("select tablename from pg_tables where schemaname = 'public'").query(String.class).list()) {
            ownerDatabase().sql("select t::text from " + table + " t").query(String.class).list().forEach(database::append);
        }
        assertThat(database.length()).isGreaterThan(1_000);
        for (String value : SENSITIVE) {
            assertThat(response).doesNotContain(value);
            assertThat(database).doesNotContain(value);
            assertThat(output.getAll()).doesNotContain(value);
        }
    }

    @Test void analysesAreIsolatedByUser() throws Exception {
        JsonNode report = scan(TEXT);
        String path = "/scans/" + report.at("/analysis/id").asString();
        String finding = report.at("/findings/0/id").asString();
        getAs(ANALYST, path).andExpect(status().isOk());
        for (var stranger : List.of(OTHER_ANALYST, ADMIN)) {
            getAs(stranger, path).andExpect(status().isNotFound());
            getAs(stranger, path + "/findings").andExpect(status().isNotFound());
            send(delete(API + path), stranger, null).andExpect(status().isNotFound());
            send(patch(API + path + "/findings/" + finding + "/classification"), stranger, Map.of("level", "PUBLIC", "reason", "motivo")).andExpect(status().isNotFound());
        }
        send(delete(API + path), ANALYST, null).andExpect(status().isNoContent());
        getAs(ANALYST, path).andExpect(status().isNotFound());
    }

    @Test void manualClassificationKeepsReasonAndSuggestion() throws Exception {
        JsonNode report = scan("CEP 58000-000");
        String path = "/scans/" + report.at("/analysis/id").asString();
        assertThat(report.at("/analysis/level").asString()).isEqualTo("INTERNAL");
        send(patch(API + path + "/findings/" + report.at("/findings/0/id").asString() + "/classification"), ANALYST, Map.of("level", "RESTRICTED", "reason", "Contrato exige sigilo"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.level").value("RESTRICTED")).andExpect(jsonPath("$.summary.byLevel.RESTRICTED").value(1)).andExpect(jsonPath("$.summary.byLevel.INTERNAL").doesNotExist());
        getAs(ANALYST, path + "/findings").andExpect(jsonPath("$.items[0].suggestedLevel").value("INTERNAL")).andExpect(jsonPath("$.items[0].level").value("RESTRICTED"))
                .andExpect(jsonPath("$.items[0].overrideReason").value("Contrato exige sigilo")).andExpect(jsonPath("$.items[0].overriddenBy").value("analyst"));
    }

    @Test void structuredTextUsesFieldNames() throws Exception {
        JsonNode report = read(postAs(ANALYST, "/scans", Map.of("format", "CSV", "text", "nome,obs\nPessoa Exemplo,ok\n")).andExpect(status().isCreated()));
        assertThat(report.at("/findings/0/fieldName").asString()).isEqualTo("nome");
        assertThat(report.at("/analysis/records").asInt()).isEqualTo(1);
        postAs(ANALYST, "/scans", Map.of("format", "XLSX", "text", "x")).andExpect(status().isUnprocessableContent());
    }

    @Test void activePoliciesProtectText() throws Exception {
        JsonNode result = read(postAs(ANALYST, "/protection/text", Map.of("text", TEXT)).andExpect(status().isOk()));
        assertThat(result.at("/content").asString()).contains("cpf: ***.***.***-**").contains("db.password=\n").contains("PSD-");
        assertThat(result.at("/risk/residualScore").asInt()).isLessThan(result.at("/risk/initialScore").asInt());
        assertThat(result.at("/changes/1/policy").asString()).isEqualTo("Restricted CPF@v1");
    }

    @Test void customRulesTakePartInTheScanOfTheirOwner() throws Exception {
        Map<String, Object> rule = Map.of("name", "Matrícula", "pattern", "MAT-\\d{5}", "confidence", 88, "classification", "RESTRICTED", "enabled", true);
        JsonNode created = read(postAs(ANALYST, "/detection-rules", rule).andExpect(status().isCreated()));
        assertThat(scan("registro MAT-12345").at("/findings/0/type").asString()).isEqualTo("CUSTOM");
        postAs(OTHER_ANALYST, "/scans", Map.of("text", "registro MAT-12345")).andExpect(jsonPath("$.analysis.summary.total").value(0));
        String path = API + "/detection-rules/" + created.at("/id").asString();
        send(put(path), OTHER_ANALYST, rule).andExpect(status().isNotFound());
        send(put(path), ANALYST, Map.of("name", "Matrícula", "pattern", "MAT-\\d{5}", "confidence", 88, "classification", "RESTRICTED", "enabled", false)).andExpect(jsonPath("$.enabled").value(false));
        assertThat(scan("registro MAT-12345").at("/findings").size()).isZero();
        postAs(ANALYST, "/detection-rules/test", Map.of("rule", rule, "sample", "x MAT-12345")).andExpect(jsonPath("$[0].start").value(2));
        postAs(ANALYST, "/detection-rules", Map.of("name", "x", "pattern", "(", "confidence", 50, "classification", "PUBLIC")).andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("INVALID_PATTERN"));
        send(delete(path), ANALYST, null).andExpect(status().isNoContent());
    }
}
