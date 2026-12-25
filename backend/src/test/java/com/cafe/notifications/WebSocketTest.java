package com.cafe.notifications;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Vrai serveur et vraies trames STOMP, identiques à celles du client mobile. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "cafe.admin-password=test-only-password")
class WebSocketTest {
    private static EmbeddedPostgres postgres;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) throws IOException {
        postgres = EmbeddedPostgres.builder().start();
        registry.add("spring.datasource.url", () -> postgres.getJdbcUrl("postgres", "postgres"));
        registry.add("spring.datasource.username", () -> "postgres");
        registry.add("spring.datasource.password", () -> "postgres");
    }

    @AfterAll
    static void stop() throws IOException {
        postgres.close();
    }

    @Value("${local.server.port}")
    private int port;

    private final HttpClient http = HttpClient.newHttpClient();
    private final ObjectMapper json = new ObjectMapper();

    private String post(String path, String token, String body) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString()).body();
    }

    @Test
    void subscriberReceivesLowStockAlert() throws Exception {
        String token = json.readTree(post("/api/auth/login", null,
                "{\"username\":\"admin\",\"password\":\"test-only-password\"}")).get("accessToken").asText();
        var frames = new LinkedBlockingQueue<String>();
        WebSocket socket = http.newWebSocketBuilder().buildAsync(URI.create("ws://localhost:" + port + "/ws"),
                new WebSocket.Listener() {
                    @Override
                    public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
                        frames.add(data.toString());
                        ws.request(1);
                        return null;
                    }
                }).get(5, TimeUnit.SECONDS);
        socket.sendText("CONNECT\naccept-version:1.2\nhost:cafe\nAuthorization:Bearer " + token + "\n\n\0", true)
                .get();
        assertThat(frames.poll(5, TimeUnit.SECONDS)).startsWith("CONNECTED");
        socket.sendText("SUBSCRIBE\nid:s0\ndestination:/topic/notifications.STOCK_MANAGE\n\n\0", true).get();
        Thread.sleep(500);

        String id = json.readTree(post("/api/inventory/ingredients", token,
                "{\"name\":\"Sucre\",\"unit\":\"kg\",\"minimumQuantity\":1}")).get("id").asText();
        post("/api/inventory/ingredients/" + id + "/movements", token, "{\"type\":\"IN\",\"quantity\":2}");
        post("/api/inventory/ingredients/" + id + "/movements", token, "{\"type\":\"OUT\",\"quantity\":1.5}");

        assertThat(frames.poll(5, TimeUnit.SECONDS)).startsWith("MESSAGE").contains("Sucre");
        socket.abort();
    }
}
