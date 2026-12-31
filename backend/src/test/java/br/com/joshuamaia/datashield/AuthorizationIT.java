package br.com.joshuamaia.datashield;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpMethod;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthorizationIT extends IntegrationTest {

    /** Columns: method, path, body and who is allowed (Admin, Security analyst, aUditor, Viewer). */
    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            GET    | /dashboard                    |      | ASUV
            GET    | /scans                        |      | AS
            POST   | /scans                        | {"text":"x"} | AS
            POST   | /protection/text              | {"text":"x"} | AS
            GET    | /jobs                         |      | AS
            GET    | /detection-rules              |      | AS
            GET    | /policies                     |      | ASUV
            GET    | /policies/conflicts           |      | ASUV
            POST   | /policies/import              | {}   | AS
            GET    | /classifications/matrix       |      | ASUV
            PUT    | /classifications/matrix/CPF   | {}   | AS
            POST   | /protection/masking           | {}   | ASUV
            POST   | /crypto/hash                  | {"content":"x"} | ASUV
            GET    | /risks/model                  |      | ASUV
            POST   | /risks/assess                 | {}   | AS
            GET    | /compliance/controls          |      | ASUV
            POST   | /compliance/assessments       |      | AS
            GET    | /audit                        |      | AU
            GET    | /audit/verification           |      | AU
            GET    | /audit/export?as=CSV          |      | AU
            GET    | /reports                      |      | ASU
            GET    | /scenarios                    |      | ASUV
            """)
    void eachProfileReachesOnlyWhatItShould(String method, String path, String body, String allowed) throws Exception {
        for (var entry : Map.of('A', ADMIN, 'S', ANALYST, 'U', AUDITOR, 'V', VIEWER).entrySet()) {
            int status = send(request(HttpMethod.valueOf(method), API + path), entry.getValue(), body).andReturn().getResponse().getStatus();
            if (allowed.indexOf(entry.getKey()) >= 0) assertThat(status).as("%s %s as %s", method, path, entry.getKey()).isNotIn(401, 403, 500);
            else assertThat(status).as("%s %s as %s", method, path, entry.getKey()).isEqualTo(403);
        }
    }

    @Test void anonymousIsRejectedWithProblemDetails() throws Exception {
        for (String path : List.of("/dashboard", "/scans", "/audit", "/crypto/keys")) {
            mvc.perform(get(API + path)).andExpect(status().isUnauthorized()).andExpect(content().contentTypeCompatibleWith("application/problem+json")).andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }
    }

    @Test void unknownRoleHasNoAccess() throws Exception { getAs(user("x", "x", "SOMETHING"), "/dashboard").andExpect(status().isForbidden()); }

    @Test void unknownPathsAreDenied() throws Exception { send(get("/anything"), ADMIN, null).andExpect(status().isForbidden()); }

    @Test void denialIsAudited() throws Exception {
        getAs(user("denied-user", "curious", "VIEWER"), "/audit").andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        getAs(AUDITOR, "/audit?outcome=DENIED&text=curious").andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.items[0].metadata.resource").value("audit"));
    }

    @Test void securityHeadersAndCorrelation() throws Exception {
        send(get(API + "/dashboard").header("X-Correlation-ID", "test-correlation-1"), VIEWER, null).andExpect(header().string("X-Correlation-ID", "test-correlation-1"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff")).andExpect(header().string("X-Frame-Options", "DENY")).andExpect(header().exists("Content-Security-Policy"));
        String replaced = send(get(API + "/dashboard").header("X-Correlation-ID", "bad value\nforged"), VIEWER, null).andReturn().getResponse().getHeader("X-Correlation-ID");
        assertThat(replaced).matches("[0-9a-f-]{36}");
    }

    @Test void invalidRequestsDoNotEchoValues() throws Exception {
        String response = postAs(ANALYST, "/scans", Map.of("text", "", "label", "123.456.789-09".repeat(20))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR")).andReturn().getResponse().getContentAsString();
        assertThat(response).doesNotContain("123.456");
        postAs(ANALYST, "/scans", "{broken").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
        getAs(ANALYST, "/scans/not-a-uuid").andExpect(status().isBadRequest());
        send(delete(API + "/dashboard"), ADMIN, null).andExpect(status().isMethodNotAllowed());
    }
}
