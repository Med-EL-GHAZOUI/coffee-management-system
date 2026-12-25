package com.cafe.system;

import com.cafe.auth.AdminBootstrap;
import com.cafe.common.ApiException;
import lombok.RequiredArgsConstructor;
import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Sauvegardes pg_dump dans le même dossier que la sauvegarde automatique. */
@Service
@RequiredArgsConstructor
public class BackupService {
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_-]+\\.dump");

    private final Clock clock;
    private final Flyway flyway;
    private final AdminBootstrap bootstrap;
    private final AppSettings settings;

    @Value("${cafe.backup-dir}")
    private Path directory;
    @Value("${spring.datasource.url}")
    private String url;
    @Value("${spring.datasource.username}")
    private String username;
    @Value("${spring.datasource.password}")
    private String password;

    public record Backup(String name, long size, Instant createdAt) {
    }

    public Path directory() {
        return directory;
    }

    public List<Backup> list() {
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(directory)) {
            List<Backup> backups = new ArrayList<>();
            for (Path file : files.filter(f -> NAME.matcher(f.getFileName().toString()).matches()).toList()) {
                backups.add(new Backup(file.getFileName().toString(), Files.size(file),
                        Files.getLastModifiedTime(file).toInstant()));
            }
            backups.sort(Comparator.comparing(Backup::createdAt).reversed());
            return backups;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public Path file(String name) {
        Path file = directory.resolve(name);
        if (!NAME.matcher(name).matches() || !Files.isRegularFile(file)) {
            throw ApiException.notFound("Sauvegarde");
        }
        return file;
    }

    /** Le préfixe « manuel » ou « avant-… » échappe à la purge automatique des 14 jours. */
    public synchronized Backup create(String prefix) {
        String name = prefix + "-" + DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS")
                .format(LocalDateTime.now(clock)) + ".dump";
        Path target = directory.resolve(name);
        try {
            Files.createDirectories(directory);
            run("pg_dump", "-Fc", "--no-owner", "-f", target.toString(), "-d", database());
            return new Backup(name, Files.size(target), Files.getLastModifiedTime(target).toInstant());
        } catch (IOException e) {
            throw failure("Sauvegarde impossible : " + e.getMessage());
        } catch (ApiException e) {
            target.toFile().delete();
            throw e;
        }
    }

    /**
     * Remplace toute la base par la sauvegarde, en une seule transaction : un échec ne change rien.
     * Les autres comptes sont bloqués pendant l'opération.
     */
    public synchronized void restore(String name) {
        Path source = file(name);
        create("avant-restauration");
        boolean wasInMaintenance = settings.maintenance();
        settings.set("maintenance", "true");
        Path script = null;
        boolean restored = false;
        try {
            script = Files.createTempFile("restore", ".sql");
            run("pg_restore", "--no-owner", "-f", script.toString(), source.toString());
            run("psql", "-v", "ON_ERROR_STOP=1", "--single-transaction", "-d", database(),
                    "-c", "drop schema public cascade", "-c", "create schema public", "-f", script.toString());
            restored = true;
            // Une sauvegarde ancienne est remise au niveau de la version actuelle.
            flyway.migrate();
            bootstrap.run(null);
            settings.set("maintenance", String.valueOf(wasInMaintenance));
        } catch (IOException e) {
            throw failure("Restauration impossible : " + e.getMessage());
        } finally {
            if (!restored) {
                settings.set("maintenance", String.valueOf(wasInMaintenance));
            }
            if (script != null) {
                script.toFile().delete();
            }
        }
    }

    private String database() {
        URI uri = URI.create(url.substring("jdbc:".length()));
        return "postgresql://" + uri.getRawAuthority() + uri.getRawPath();
    }

    private void run(String... command) throws IOException {
        Path errors = Files.createTempFile("pg", ".log");
        try {
            List<String> line = new ArrayList<>(List.of(command));
            if (!command[0].equals("pg_restore")) {
                line.add(1, "-U");
                line.add(2, username);
            }
            ProcessBuilder builder = new ProcessBuilder(line)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(errors.toFile());
            builder.environment().put("PGPASSWORD", password);
            Process process = builder.start();
            if (!process.waitFor(5, TimeUnit.MINUTES)) {
                process.destroyForcibly();
                throw failure(command[0] + " : délai dépassé");
            }
            if (process.exitValue() != 0) {
                String message = new String(Files.readAllBytes(errors), StandardCharsets.UTF_8).strip();
                throw failure(command[0] + " : " + message.substring(Math.max(0, message.length() - 300)));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw failure("Opération interrompue");
        } finally {
            errors.toFile().delete();
        }
    }

    private static ApiException failure(String message) {
        return new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, message);
    }
}
