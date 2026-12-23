package com.cafe;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** Base des tests : un vrai PostgreSQL embarqué partagé, sans Docker. */
@SpringBootTest(properties = "cafe.admin-password=test-only-password")
@AutoConfigureMockMvc
public abstract class IntegrationTest {
    protected static final String TEST_PASSWORD = "test-only-password";
    private static final EmbeddedPostgres POSTGRES = start();

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected ObjectMapper json;

    private static EmbeddedPostgres start() {
        try {
            return EmbeddedPostgres.builder().start();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> POSTGRES.getJdbcUrl("postgres", "postgres"));
        registry.add("spring.datasource.username", () -> "postgres");
        registry.add("spring.datasource.password", () -> "postgres");
    }

    public record Reply(int status, JsonNode body) {
        public String text(String field) {
            return body.get(field).asText();
        }
    }

    protected String login(String username) throws Exception {
        return send(post("/api/auth/login"), null,
                Map.of("username", username, "password", TEST_PASSWORD)).text("accessToken");
    }

    protected String admin() throws Exception {
        return login("admin");
    }

    /** Crée un employé avec un rôle donné et retourne son jeton. */
    protected String employee(String role) throws Exception {
        String username = role.toLowerCase() + "-" + System.nanoTime();
        send(post("/api/users"), admin(), Map.of("fullName", role, "username", username,
                "password", TEST_PASSWORD, "roles", new String[]{role}));
        return login(username);
    }

    protected Reply send(MockHttpServletRequestBuilder request, String token, Object body) throws Exception {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        }
        var response = mvc.perform(request).andReturn().getResponse();
        String content = response.getContentAsString();
        boolean isJson = String.valueOf(response.getContentType()).contains("json");
        return new Reply(response.getStatus(), isJson && !content.isEmpty() ? json.readTree(content) : null);
    }

    protected Reply fetch(String url, String token) throws Exception {
        return send(get(url), token, null);
    }
}
