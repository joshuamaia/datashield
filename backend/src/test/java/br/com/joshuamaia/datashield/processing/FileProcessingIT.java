package br.com.joshuamaia.datashield.processing;

import br.com.joshuamaia.datashield.IntegrationTest;
import br.com.joshuamaia.datashield.processing.application.usecases.FileProcessingService;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.JsonNode;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class FileProcessingIT extends IntegrationTest {

    @Autowired FileProcessingService service;

    private JsonNode upload(RequestPostProcessor who, String name, byte[] content, String... params) throws Exception {
        var request = multipart(API + "/files").file(new MockMultipartFile("file", name, null, content));
        for (int i = 0; i < params.length; i += 2) request.param(params[i], params[i + 1]);
        return read(mvc.perform(request.with(who)).andExpect(status().isAccepted()));
    }

    private JsonNode await(RequestPostProcessor who, String id) {
        return Awaitility.await().atMost(Duration.ofSeconds(60)).pollInterval(Duration.ofMillis(50))
                .until(() -> read(getAs(who, "/jobs/" + id)), job -> List.of("COMPLETED", "FAILED", "CANCELLED").contains(job.at("/status").asString()));
    }

    private static byte[] sample(String name) throws Exception { return Files.readAllBytes(Path.of("../samples", name)); }

    private static byte[] largeCsv(int rows) {
        StringBuilder csv = new StringBuilder("nome,cpf,email\n");
        for (int i = 0; i < rows; i++) csv.append("Pessoa Exemplo,123.456.789-09,p").append(i).append("@example.com\n");
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static long storedFiles() throws Exception {
        try (Stream<Path> files = Files.walk(Path.of("target/test-storage"))) { return files.filter(Files::isRegularFile).count(); }
    }

    @ParameterizedTest
    @CsvSource({"customers.csv,000.000.101-54", "financial-data.json,4111 1111 1111 1111", "healthcare.xml,000.000.501-14", "application-config.txt,Synthetic-Passw0rd-Example"})
    void protectsEveryTextFormat(String name, String original) throws Exception {
        assertThat(new String(sample(name), StandardCharsets.UTF_8)).contains(original.startsWith("000.000.501") ? "000.000.501-" : original);
        JsonNode job = await(ANALYST, upload(ANALYST, name, sample(name), "exposure", "PARTNER").at("/id").asString());
        assertThat(job.at("/status").asString()).isEqualTo("COMPLETED");
        assertThat(job.at("/progress").asInt()).isEqualTo(100);
        assertThat(job.at("/processedUnits").asLong()).isPositive().isEqualTo(job.at("/totalUnits").asLong());
        String id = job.at("/id").asString();
        var response = getAs(ANALYST, "/jobs/" + id + "/download").andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store")).andReturn().getResponse();
        assertThat(response.getHeader("Content-Disposition")).startsWith("attachment").contains(name.substring(name.lastIndexOf('.')));
        assertThat(response.getContentAsString(StandardCharsets.UTF_8)).isNotBlank().doesNotContain(original).doesNotContain("000.000.501-");
        String preview = getAs(ANALYST, "/jobs/" + id + "/preview").andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(preview).contains("technique").doesNotContain(original);
        getAs(ANALYST, "/scans/" + job.at("/analysisId").asString()).andExpect(jsonPath("$.source").value("FILE")).andExpect(jsonPath("$.summary.protectedCount").isNumber());
    }

    @Test void protectsSpreadsheetWithoutFormulas() throws Exception {
        String id = upload(ANALYST, "employees.xlsx", sample("employees.xlsx")).at("/id").asString();
        assertThat(await(ANALYST, id).at("/status").asString()).isEqualTo("COMPLETED");
        byte[] output = getAs(ANALYST, "/jobs/" + id + "/download").andReturn().getResponse().getContentAsByteArray();
        try (XSSFWorkbook book = new XSSFWorkbook(new ByteArrayInputStream(output))) {
            var sheet = book.getSheet("Funcionarios");
            assertThat(sheet.getRow(0).getCell(1).getStringCellValue()).isEqualTo("nome");
            assertThat(sheet.getRow(1).getCell(2).getStringCellValue()).isEqualTo("***.***.***-**");
            sheet.forEach(row -> row.forEach(cell -> assertThat(cell.getCellType()).isNotEqualTo(CellType.FORMULA)));
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            broken.json | {"cpf": "123.456.789-09"                                             | MALFORMED_CONTENT
            broken.xml  | <a><b></a>                                                           | MALFORMED_CONTENT
            xxe.xml     | <!DOCTYPE r [<!ENTITY x SYSTEM "file:///etc/passwd">]><r>&x;</r>     | XML_DOCTYPE_NOT_ALLOWED
            program.txt | MZ executable                                                        | EXECUTABLE_CONTENT
            fake.xlsx   | not a spreadsheet                                                    | CONTENT_MISMATCH
            """)
    void hostileOrBrokenFilesFailSafely(String name, String content, String code) throws Exception {
        String id = upload(ANALYST, name, content.getBytes(StandardCharsets.UTF_8)).at("/id").asString();
        JsonNode job = await(ANALYST, id);
        assertThat(job.at("/status").asString()).isEqualTo("FAILED");
        assertThat(job.at("/errorCode").asString()).isEqualTo(code);
        getAs(ANALYST, "/jobs/" + id + "/download").andExpect(status().isConflict());
    }

    @ParameterizedTest @ValueSource(strings = {"a.exe", "a.xlsm", "noextension", "a.csv.sh"})
    void otherExtensionsAreRefused(String name) throws Exception {
        mvc.perform(multipart(API + "/files").file(new MockMultipartFile("file", name, null, "x".getBytes())).with(ANALYST)).andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("UNSUPPORTED_FILE_TYPE"));
    }

    @Test void sizeAndEmptinessAreChecked() throws Exception {
        long before = storedFiles();
        mvc.perform(multipart(API + "/files").file(new MockMultipartFile("file", "a.txt", null, new byte[11 * 1024 * 1024])).with(ANALYST)).andExpect(status().isContentTooLarge());
        mvc.perform(multipart(API + "/files").file(new MockMultipartFile("file", "a.txt", null, new byte[0])).with(ANALYST)).andExpect(status().isUnprocessableContent());
        assertThat(storedFiles()).isLessThanOrEqualTo(before);
    }

    @Test void fileNameCannotEscapeTheStorageNorLeakData() throws Exception {
        JsonNode job = upload(ANALYST, "../../etc/123.456.789-09.txt", "ok".getBytes());
        assertThat(job.at("/fileLabel").asString()).doesNotContain("..").doesNotContain("123.456");
        await(ANALYST, job.at("/id").asString());
        assertThat(Files.exists(Path.of("target/etc"))).isFalse();
    }

    @Test void runningJobCanBeCancelled() throws Exception {
        RequestPostProcessor who = user("cancel-user", "cancel", "SECURITY_ANALYST");
        String id = upload(who, "big.csv", largeCsv(150_000)).at("/id").asString();
        postAs(who, "/jobs/" + id + "/cancel", null).andExpect(status().isAccepted());
        assertThat(await(who, id).at("/status").asString()).isEqualTo("CANCELLED");
        postAs(who, "/jobs/" + id + "/cancel", null).andExpect(status().isConflict());
        getAs(who, "/jobs/" + id + "/download").andExpect(status().isConflict());
        getAs(AUDITOR, "/audit?outcome=CANCELLED&processingId=" + id).andExpect(jsonPath("$.total").value(1));
    }

    @Test void streamReportsTheRealStages() throws Exception {
        RequestPostProcessor who = user("stream-user", "stream", "SECURITY_ANALYST");
        String id = upload(who, "medium.csv", largeCsv(20_000)).at("/id").asString();
        var stream = getAs(who, "/jobs/" + id + "/events").andExpect(request().asyncStarted()).andReturn();
        stream.getAsyncResult(60_000);
        List<Integer> progress = new ArrayList<>();
        Set<String> stages = new LinkedHashSet<>();
        for (String line : stream.getResponse().getContentAsString(StandardCharsets.UTF_8).split("\n")) {
            if (!line.startsWith("data:")) continue;
            JsonNode event = json.readTree(line.substring(5));
            progress.add(event.at("/progress").asInt());
            stages.add(event.at("/status").asString());
        }
        assertThat(progress).isSorted().endsWith(100).hasSizeGreaterThan(5);
        assertThat(stages).endsWith("PROTECTING", "GENERATING_OUTPUT", "COMPLETED");
    }

    @Test void jobsAreIsolatedByUser() throws Exception {
        String id = upload(ANALYST, "a.txt", "cpf 123.456.789-09".getBytes()).at("/id").asString();
        await(ANALYST, id);
        for (var stranger : List.of(OTHER_ANALYST, ADMIN)) {
            for (String path : List.of("", "/events", "/download", "/preview")) getAs(stranger, "/jobs/" + id + path).andExpect(status().isNotFound());
            postAs(stranger, "/jobs/" + id + "/cancel", null).andExpect(status().isNotFound());
            send(delete(API + "/jobs/" + id), stranger, null).andExpect(status().isNotFound());
        }
        send(delete(API + "/jobs/" + id), ANALYST, null).andExpect(status().isNoContent());
        getAs(ANALYST, "/jobs/" + id).andExpect(status().isNotFound());
    }

    @Test void resultsExpireAndLeaveTheDisk() throws Exception {
        RequestPostProcessor who = user("expire-user", "expire", "SECURITY_ANALYST");
        String id = upload(who, "a.txt", "cpf 123.456.789-09".getBytes()).at("/id").asString();
        await(who, id);
        Path directory = Path.of("target/test-storage", UUID.nameUUIDFromBytes("expire-user".getBytes()).toString(), id);
        assertThat(directory.resolve("output.bin")).exists();
        assertThat(directory.resolve("input.bin")).doesNotExist();
        ownerDatabase().sql("update processing_job set expires_at = now() - interval '1 minute' where id = cast(? as uuid)").param(id).update();
        getAs(who, "/jobs/" + id + "/download").andExpect(status().isGone()).andExpect(jsonPath("$.code").value("RESULT_EXPIRED"));
        service.purgeExpired();
        assertThat(directory).doesNotExist();
    }

    @Test void encryptionPolicyIssuesAUsableTemporaryKey() throws Exception {
        String definition = "{\"logic\":\"ALL\",\"conditions\":[{\"attribute\":\"FIELD_NAME\",\"operator\":\"EQUALS\",\"values\":[\"segredo_ficha\"]}],\"action\":{\"technique\":\"ENCRYPT_AES_GCM\"}}";
        JsonNode policy = read(postAs(ANALYST, "/policies", "{\"name\":\"Encrypt\",\"priority\":999,\"definition\":" + definition + "}").andExpect(status().isCreated()));
        String policyPath = "/policies/" + policy.at("/id").asString();
        postAs(ANALYST, policyPath + "/activate", null).andExpect(status().isOk());
        String id = upload(ANALYST, "a.csv", "segredo_ficha,b\nmaria@example.com,1\n".getBytes()).at("/id").asString();
        JsonNode job = await(ANALYST, id);
        postAs(ANALYST, policyPath + "/deactivate", null).andExpect(status().isOk());
        assertThat(job.at("/policies").asString()).contains("Encrypt@v1");
        String payload = getAs(ANALYST, "/jobs/" + id + "/download").andReturn().getResponse().getContentAsString().split("\n")[1].split(",")[0];
        Map<String, String> decrypt = Map.of("algorithm", "AES_256_GCM", "keyId", job.at("/encryptionKeyId").asString(), "content", payload);
        postAs(ANALYST, "/crypto/decrypt", decrypt).andExpect(status().isOk()).andExpect(jsonPath("$.output").value("maria@example.com"));
        postAs(OTHER_ANALYST, "/crypto/decrypt", decrypt).andExpect(status().isNotFound());
    }

    @Test void interruptedJobsAreClosedAtStartup() throws Exception {
        String id = upload(ANALYST, "a.txt", "ok".getBytes()).at("/id").asString();
        await(ANALYST, id);
        ownerDatabase().sql("update processing_job set status = 'SCANNING', expires_at = null where id = cast(? as uuid)").param(id).update();
        service.failInterrupted();
        getAs(ANALYST, "/jobs/" + id).andExpect(jsonPath("$.status").value("FAILED")).andExpect(jsonPath("$.errorCode").value("INTERRUPTED"));
    }
}
