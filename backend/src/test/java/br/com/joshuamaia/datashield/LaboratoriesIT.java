package br.com.joshuamaia.datashield;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockMultipartFile;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Masking, anonymisation, cryptography and hashing endpoints. */
class LaboratoriesIT extends IntegrationTest {

    private static Map<String, Object> item(String value, String type) { return Map.of("value", value, "type", type); }

    @Test void maskingFollowsTheConfiguration() throws Exception {
        postAs(VIEWER, "/protection/masking", Map.of("items", List.of(item("123.456.789-00", "CPF")))).andExpect(jsonPath("$.results[0]").value("***.***.789-**")).andExpect(jsonPath("$.notice.pt").isNotEmpty());
        postAs(VIEWER, "/protection/masking", Map.of("items", List.of(item("ABCDEF", "CUSTOM")), "config", Map.of("mode", "KEEP_PREFIX", "visibleStart", 2, "visibleEnd", 0, "maskCharacter", "#"))).andExpect(jsonPath("$.results[0]").value("AB####"));
        postAs(VIEWER, "/protection/masking", Map.of("items", List.of(item("ABC", "CUSTOM")), "config", Map.of("mode", "POSITIONS", "visibleStart", 0, "visibleEnd", 0, "positions", "x"))).andExpect(status().isUnprocessableContent());
    }

    @Test void pseudonymsDependOnUserAndScope() throws Exception {
        Map<String, Object> request = Map.of("items", List.of(item("a@example.com", "EMAIL"), item("a@example.com", "EMAIL")), "technique", "PSEUDONYMIZE_HMAC", "level", 1, "scope", "projeto");
        JsonNode mine = read(postAs(ANALYST, "/protection/pseudonymization", request).andExpect(status().isOk())).at("/results");
        assertThat(mine.get(0)).isEqualTo(mine.get(1));
        assertThat(read(postAs(ANALYST, "/protection/pseudonymization", request)).at("/results")).isEqualTo(mine);
        assertThat(read(postAs(OTHER_ANALYST, "/protection/pseudonymization", request)).at("/results")).isNotEqualTo(mine);
        postAs(ANALYST, "/protection/anonymization", request).andExpect(status().isUnprocessableContent());
    }

    @Test void generalisationRaisesK() throws Exception {
        List<Map<String, String>> rows = List.of(Map.of("idade", "31", "cep", "58010-000"), Map.of("idade", "34", "cep", "58020-000"), Map.of("idade", "38", "cep", "58030-000"));
        postAs(VIEWER, "/protection/dataset", Map.of("rows", rows, "quasiIdentifiers", List.of("idade", "cep"), "targetK", 3, "columns",
                Map.of("idade", Map.of("type", "AGE", "technique", "GENERALIZE", "level", 2), "cep", Map.of("type", "CEP", "technique", "GENERALIZE", "level", 2))))
                .andExpect(jsonPath("$.before.k").value(1)).andExpect(jsonPath("$.after.k").value(3)).andExpect(jsonPath("$.after.satisfied").value(true)).andExpect(jsonPath("$.rows[0].idade").value("30-40"));
    }

    @ParameterizedTest @ValueSource(strings = {"AES_256_GCM", "RSA_OAEP_SHA256", "HYBRID_RSA_AES"})
    void encryptsAndDecryptsWithTemporaryKeys(String algorithm) throws Exception {
        JsonNode key = read(postAs(VIEWER, "/crypto/keys", Map.of("algorithm", algorithm)).andExpect(status().isCreated()));
        assertThat(json.writeValueAsString(key)).doesNotContain("PRIVATE");
        String id = key.at("/id").asString();
        JsonNode encrypted = read(postAs(VIEWER, "/crypto/encrypt", Map.of("algorithm", algorithm, "keyId", id, "content", "olá")).andExpect(status().isOk()));
        assertThat(encrypted.at("/inputBytes").asInt()).isEqualTo(4);
        String payload = encrypted.at("/output").asString();
        postAs(VIEWER, "/crypto/decrypt", Map.of("algorithm", algorithm, "keyId", id, "content", payload)).andExpect(jsonPath("$.output").value("olá"));
        postAs(VIEWER, "/crypto/decrypt", Map.of("algorithm", algorithm, "keyId", id, "content", payload.substring(0, payload.length() - 6) + "AAAAAA")).andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("DECRYPTION_FAILED"));
        postAs(ADMIN, "/crypto/decrypt", Map.of("algorithm", algorithm, "keyId", id, "content", payload)).andExpect(status().isNotFound());
        send(delete(API + "/crypto/keys/" + id), VIEWER, null).andExpect(status().isNoContent());
        postAs(VIEWER, "/crypto/decrypt", Map.of("algorithm", algorithm, "keyId", id, "content", payload)).andExpect(jsonPath("$.code").value("KEY_NOT_FOUND"));
    }

    @Test void keyMustFitTheAlgorithm() throws Exception {
        String id = read(postAs(VIEWER, "/crypto/keys", Map.of("algorithm", "AES_256_GCM"))).at("/id").asString();
        postAs(VIEWER, "/crypto/encrypt", Map.of("algorithm", "RSA_OAEP_SHA256", "keyId", id, "content", "x")).andExpect(jsonPath("$.code").value("KEY_ALGORITHM_MISMATCH"));
    }

    @Test void hashesVerifyAndRefuseObsoleteAlgorithms() throws Exception {
        String abc = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
        postAs(VIEWER, "/crypto/hash", Map.of("algorithm", "SHA_256", "content", "abc")).andExpect(jsonPath("$.hash").value(abc)).andExpect(jsonPath("$.bits").value(256));
        postAs(VIEWER, "/crypto/verify", Map.of("algorithm", "SHA_256", "content", "abc", "expected", abc.toUpperCase())).andExpect(jsonPath("$.matches").value(true));
        for (String weak : List.of("MD5", "SHA_1")) postAs(VIEWER, "/crypto/hash", Map.of("algorithm", weak, "content", "abc")).andExpect(status().isBadRequest());
        postAs(VIEWER, "/crypto/legacy", Map.of("content", "abc")).andExpect(jsonPath("$.hashes.length()").value(2)).andExpect(jsonPath("$.warning.en").isNotEmpty());
        postAs(VIEWER, "/crypto/hash", Map.of("content", "abc", "secret", "chave-sintetica")).andExpect(jsonPath("$.algorithm").value("HMAC_SHA256"));
        mvc.perform(multipart(API + "/crypto/files/hash").file(new MockMultipartFile("file", "a", null, "abc".getBytes())).param("expected", abc).with(VIEWER)).andExpect(jsonPath("$.matches").value(true));
        postAs(VIEWER, "/crypto/avalanche", Map.of("algorithm", "SHA_256", "first", "a", "second", "b")).andExpect(jsonPath("$.totalBits").value(256));
    }

    @ParameterizedTest @ValueSource(strings = {"ARGON2ID", "BCRYPT"})
    void passwordHashesAreSalted(String scheme) throws Exception {
        JsonNode result = read(postAs(VIEWER, "/crypto/passwords/hash", Map.of("scheme", scheme, "password", "Synthetic-1")));
        assertThat(result.at("/first").asString()).isNotEqualTo(result.at("/second").asString());
        postAs(VIEWER, "/crypto/passwords/verify", Map.of("password", "Synthetic-1", "hash", result.at("/first").asString())).andExpect(jsonPath("$.matches").value(true));
        postAs(VIEWER, "/crypto/passwords/verify", Map.of("password", "other", "hash", result.at("/first").asString())).andExpect(jsonPath("$.matches").value(false));
    }

    @Test void abusivePasswordCostIsNotExecuted() throws Exception {
        for (String hash : List.of("$argon2id$v=19$m=999999,t=99,p=1$c2FsdHNhbHQ$aGFzaA", "$2a$31$" + "a".repeat(53), "nonsense")) {
            postAs(VIEWER, "/crypto/passwords/verify", Map.of("password", "x", "hash", hash)).andExpect(status().isOk()).andExpect(jsonPath("$.matches").value(false));
        }
    }

    @Test void remainingDemonstrations() throws Exception {
        postAs(VIEWER, "/crypto/base64", Map.of("content", "olá", "decode", false)).andExpect(jsonPath("$.result").value("b2zDoQ=="));
        postAs(VIEWER, "/crypto/base64", Map.of("content", "b2zDoQ==", "decode", true)).andExpect(jsonPath("$.result").value("olá"));
        postAs(VIEWER, "/crypto/base64", Map.of("content", "/w==", "decode", true)).andExpect(jsonPath("$.code").value("INVALID_BASE64"));
        postAs(VIEWER, "/crypto/low-entropy", Map.of("cpf", "123.456.789-09")).andExpect(jsonPath("$.recovered").value(true));
        postAs(VIEWER, "/crypto/low-entropy", Map.of("cpf", "123.456.789-00")).andExpect(jsonPath("$.code").value("INVALID_CPF"));
        postAs(VIEWER, "/crypto/benchmark", Map.of("content", "x")).andExpect(jsonPath("$.length()").value(5));
    }
}
