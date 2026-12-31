package br.com.joshuamaia.datashield;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Publishes the contract the BFF is tested against and fails when the versioned copy is out of date. */
class OpenApiIT extends IntegrationTest {

    @Test void versionedContractIsCurrent() throws Exception {
        String document = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        JsonMapper mapper = JsonMapper.builder().enable(tools.jackson.databind.SerializationFeature.INDENT_OUTPUT)
                .enable(tools.jackson.databind.SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS).build();
        Object current = mapper.treeToValue(mapper.readTree(document), java.util.TreeMap.class);
        Files.writeString(Path.of("target/openapi.json"), mapper.writeValueAsString(current) + "\n");
        Path versioned = Path.of("../docs/openapi/backend.json");
        assertThat(versioned).as("run scripts/update-openapi.sh").exists();
        JsonNode expected = mapper.readTree(Files.readString(versioned));
        assertThat(expected).as("docs/openapi/backend.json is out of date: run scripts/update-openapi.sh").isEqualTo(mapper.valueToTree(current));
    }
}
