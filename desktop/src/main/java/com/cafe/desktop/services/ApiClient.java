package com.cafe.desktop.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;

/** Client REST. Les jetons restent en mémoire : rien de sensible n'est écrit sur le disque. */
public class ApiClient {
    public static final ObjectMapper JSON = new ObjectMapper();
    /** Accès par Tailscale Funnel : la même adresse au café comme à distance. */
    private static final String SERVER_URL = "https://cafe.tail15327e.ts.net";

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
    private volatile String accessToken;
    private volatile String refreshToken;
    private volatile JsonNode user;

    public String baseUrl() {
        return SERVER_URL;
    }

    public JsonNode user() {
        return user;
    }

    public boolean can(String permission) {
        if (user != null) {
            for (JsonNode p : user.get("permissions")) {
                if (p.asText().equals(permission)) {
                    return true;
                }
            }
        }
        return false;
    }

    public void login(String username, String password) {
        store(parse(send("POST", "/api/auth/login",
                Map.of("username", username, "password", password), null)));
    }

    public void logout() {
        try {
            post("/api/auth/logout", null);
        } catch (RuntimeException ignored) {
            // La session locale est effacée même si le serveur est injoignable.
        }
        accessToken = null;
        refreshToken = null;
        user = null;
    }

    public JsonNode get(String path) {
        return call("GET", path, null);
    }

    public JsonNode post(String path, Object body) {
        return call("POST", path, body);
    }

    public JsonNode put(String path, Object body) {
        return call("PUT", path, body);
    }

    public JsonNode delete(String path) {
        return call("DELETE", path, null);
    }

    public byte[] bytes(String path) {
        return authorized("GET", path, null).body();
    }

    public String text(String path) {
        return new String(authorized("GET", path, null).body(), StandardCharsets.UTF_8);
    }

    public void download(String path, Path target) throws IOException {
        java.nio.file.Files.write(target, authorized("GET", path, null).body());
    }

    private JsonNode call(String method, String path, Object body) {
        return parse(authorized(method, path, body));
    }

    private HttpResponse<byte[]> authorized(String method, String path, Object body) {
        String used = accessToken;
        try {
            return send(method, path, body, used);
        } catch (ApiException e) {
            if (e.status() != 401 || !refresh(used)) {
                throw e;
            }
            return send(method, path, body, accessToken);
        }
    }

    /** Un seul rafraîchissement à la fois : le jeton de rafraîchissement est à usage unique. */
    private synchronized boolean refresh(String expired) {
        if (accessToken != null && !accessToken.equals(expired)) {
            return true;
        }
        if (refreshToken == null) {
            return false;
        }
        store(parse(send("POST", "/api/auth/refresh", Map.of("refreshToken", refreshToken), null)));
        return true;
    }

    private void store(JsonNode tokens) {
        accessToken = tokens.get("accessToken").asText();
        refreshToken = tokens.get("refreshToken").asText();
        user = tokens.get("user");
    }

    private HttpResponse<byte[]> send(String method, String path, Object body, String token) {
        HttpResponse<byte[]> response;
        try {
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                    // Sauvegardes, restauration et export peuvent être longs.
                    .timeout(Duration.ofSeconds(path.startsWith("/api/system/") ? 360 : 15));
            if (token != null) {
                request.header("Authorization", "Bearer " + token);
            }
            if (body instanceof byte[] file) {
                request.header("Content-Type", "application/octet-stream")
                        .method(method, HttpRequest.BodyPublishers.ofByteArray(file));
            } else if (body != null) {
                request.header("Content-Type", "application/json")
                        .method(method, HttpRequest.BodyPublishers.ofByteArray(JSON.writeValueAsBytes(body)));
            } else {
                request.method(method, HttpRequest.BodyPublishers.noBody());
            }
            response = http.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
        } catch (IOException e) {
            throw new OfflineException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new OfflineException(e);
        }
        if (response.statusCode() >= 400) {
            String message = "Erreur " + response.statusCode();
            try {
                message = JSON.readTree(response.body()).path("detail").asText(message);
            } catch (IOException ignored) {
                // Réponse sans corps JSON.
            }
            if (response.statusCode() == 403) {
                message = "Accès refusé";
            }
            throw new ApiException(response.statusCode(), message);
        }
        return response;
    }

    private static JsonNode parse(HttpResponse<byte[]> response) {
        try {
            return response.body().length == 0 ? JSON.nullNode() : JSON.readTree(response.body());
        } catch (IOException e) {
            throw new ApiException(response.statusCode(), "Réponse illisible");
        }
    }
}
