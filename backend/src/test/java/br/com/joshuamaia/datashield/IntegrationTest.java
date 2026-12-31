package br.com.joshuamaia.datashield;

import org.junit.jupiter.api.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.stream.Stream;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** Whole application against a real PostgreSQL, connected with the same restricted role used in production. */
@Tag("integration")
@SpringBootTest(properties = {"logging.structured.format.console=ecs", "datashield.processing.workers=2", "datashield.storage.path=target/test-storage"})
@AutoConfigureMockMvc
public abstract class IntegrationTest {

    protected static final String API = "/api/v1";
    protected static final RequestPostProcessor ADMIN = user("admin-id", "admin", "ADMIN");
    protected static final RequestPostProcessor ANALYST = user("analyst-id", "analyst", "SECURITY_ANALYST");
    protected static final RequestPostProcessor OTHER_ANALYST = user("other-id", "other", "SECURITY_ANALYST");
    protected static final RequestPostProcessor AUDITOR = user("auditor-id", "auditor", "AUDITOR");
    protected static final RequestPostProcessor VIEWER = user("viewer-id", "viewer", "VIEWER");

    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7-alpine").withInitScript("create-app-role.sql");

    static { POSTGRES.start(); }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", () -> "datashield_app");
        registry.add("spring.datasource.password", () -> "app");
        registry.add("spring.flyway.user", POSTGRES::getUsername);
        registry.add("spring.flyway.password", POSTGRES::getPassword);
    }

    @Autowired protected MockMvc mvc;
    @Autowired protected JsonMapper json;
    @Autowired protected JdbcClient appDatabase;

    /** Connection of the schema owner, used to simulate a hostile administrator or the passing of time. */
    protected static JdbcClient ownerDatabase() {
        return JdbcClient.create(new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword()));
    }

    protected static RequestPostProcessor user(String id, String name, String... roles) {
        return jwt().jwt(j -> j.subject(id).claim("preferred_username", name)).authorities(Stream.of(roles).map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toArray(SimpleGrantedAuthority[]::new));
    }

    protected ResultActions send(AbstractMockHttpServletRequestBuilder<?> request, RequestPostProcessor who, Object body) throws Exception {
        request.with(who);
        if (body != null) request.contentType(MediaType.APPLICATION_JSON).content(body instanceof String s ? s : json.writeValueAsString(body));
        return mvc.perform(request);
    }

    protected ResultActions getAs(RequestPostProcessor who, String path) throws Exception { return send(get(API + path), who, null); }
    protected ResultActions postAs(RequestPostProcessor who, String path, Object body) throws Exception { return send(post(API + path), who, body); }

    protected JsonNode read(ResultActions actions) throws Exception {
        return json.readTree(actions.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }
}
