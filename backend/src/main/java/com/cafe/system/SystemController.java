package com.cafe.system;

import com.cafe.audit.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.lang.management.ManagementFactory;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Journal d'audit, état du système et sauvegardes. */
@RestController
@RequestMapping("/api/system")
@PreAuthorize("hasAuthority('SYSTEM_MANAGE')")
@RequiredArgsConstructor
public class SystemController {
    private final JdbcTemplate jdbc;
    private final BackupService backups;
    private final AuditService audit;
    private final Clock clock;

    @GetMapping("/audit")
    List<Map<String, Object>> audit(@RequestParam(required = false) String user,
                                    @RequestParam(required = false)
                                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                    @RequestParam(required = false)
                                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        StringBuilder sql = new StringBuilder("select created_at as \"createdAt\", coalesce(username, '') as username, "
                + "action, coalesce(details, '') as details from audit_logs where true");
        List<Object> values = new ArrayList<>();
        if (user != null && !user.isBlank()) {
            sql.append(" and strpos(lower(username), lower(?)) > 0");
            values.add(user.trim());
        }
        if (from != null) {
            sql.append(" and created_at >= ?");
            values.add(Timestamp.from(from.atStartOfDay(clock.getZone()).toInstant()));
        }
        if (to != null) {
            sql.append(" and created_at < ?");
            values.add(Timestamp.from(to.plusDays(1).atStartOfDay(clock.getZone()).toInstant()));
        }
        List<Map<String, Object>> rows = jdbc.queryForList(
                sql.append(" order by created_at desc limit 500").toString(), values.toArray());
        rows.forEach(row -> row.put("createdAt", ((Timestamp) row.get("createdAt")).toInstant()));
        return rows;
    }

    @GetMapping("/status")
    Map<String, Object> status() {
        Map<String, Object> status = new LinkedHashMap<>();
        String version = getClass().getPackage().getImplementationVersion();
        status.put("version", version == null ? "développement" : version);
        status.put("java", System.getProperty("java.version"));
        status.put("startedAt", Instant.ofEpochMilli(ManagementFactory.getRuntimeMXBean().getStartTime()));
        status.put("database", "PostgreSQL " + jdbc.queryForObject("show server_version", String.class));
        status.put("databaseSize", jdbc.queryForObject(
                "select pg_size_pretty(pg_database_size(current_database()))", String.class));
        status.put("schema", jdbc.queryForObject("select version from flyway_schema_history where success "
                + "order by installed_rank desc limit 1", String.class));
        File disk = backups.directory().toAbsolutePath().toFile();
        while (disk != null && !disk.exists()) {
            disk = disk.getParentFile();
        }
        status.put("diskFree", disk == null ? 0 : disk.getUsableSpace());
        status.put("diskTotal", disk == null ? 0 : disk.getTotalSpace());
        status.put("lastBackup", backups.list().stream().findFirst().map(BackupService.Backup::createdAt).orElse(null));
        return status;
    }

    @GetMapping("/backups")
    List<BackupService.Backup> list() {
        return backups.list();
    }

    @PostMapping("/backups")
    @ResponseStatus(HttpStatus.CREATED)
    BackupService.Backup create() {
        BackupService.Backup backup = backups.create("manuel");
        audit.log("BACKUP_CREATE", backup.name());
        return backup;
    }

    @GetMapping("/backups/{name}")
    ResponseEntity<Resource> download(@PathVariable String name) {
        Resource file = new FileSystemResource(backups.file(name));
        audit.log("BACKUP_DOWNLOAD", name);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM).body(file);
    }
}
