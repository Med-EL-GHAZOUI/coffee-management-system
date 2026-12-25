package com.cafe.desktop.services;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

/** Adresse publique du serveur (Tailscale Funnel), lue dans le conteneur : connue sur le PC serveur seulement. */
public final class RemoteAccess {

    /** url est nulle si l'accès à distance n'est pas activé sur ce poste. */
    public record Status(String url, boolean reachable) {
    }

    private RemoteAccess() {
    }

    public static Status check() {
        String url = publicUrl(tailscaleStatus());
        return new Status(url, url != null && answers(url));
    }

    static String publicUrl(String statusJson) {
        try {
            var status = ApiClient.JSON.readTree(statusJson);
            String name = status.path("Self").path("DNSName").asText("").replaceAll("\\.$", "");
            boolean running = "Running".equals(status.path("BackendState").asText());
            return running && !name.isEmpty() ? "https://" + name : null;
        } catch (IOException e) {
            return null;
        }
    }

    private static String tailscaleStatus() {
        Path output = null;
        try {
            output = Files.createTempFile("tailscale", ".json");
            Process process = new ProcessBuilder("docker", "compose", "-p", "cafe", "exec", "-T", "tailscale",
                    "tailscale", "status", "--json")
                    .redirectOutput(output.toFile())
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
            if (!process.waitFor(10, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return "";
            }
            return process.exitValue() == 0 ? Files.readString(output) : "";
        } catch (IOException e) {
            return "";
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "";
        } finally {
            if (output != null) {
                output.toFile().delete();
            }
        }
    }

    private static boolean answers(String url) {
        try {
            HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
            HttpRequest request = HttpRequest.newBuilder(URI.create(url + "/api/health"))
                    .timeout(Duration.ofSeconds(10)).build();
            return http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode() == 200;
        } catch (IOException | IllegalArgumentException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
