package com.cafe.system;

import com.cafe.audit.AuditService;
import com.cafe.common.ApiException;
import com.cafe.payments.CashService;
import com.cafe.payments.PaymentService;
import com.cafe.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Corrections de caisse, export complet, remise à zéro et restauration. */
@RestController
@RequestMapping("/api/system")
@PreAuthorize("hasAuthority('SYSTEM_MANAGE')")
@RequiredArgsConstructor
public class DataController {
    /** Jamais exportés : de quoi se connecter à la place de quelqu'un. */
    private static final Set<String> SECRET_TABLES = Set.of("refresh_tokens");
    private static final Set<String> SECRET_COLUMNS = Set.of("password_hash");

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private final PaymentService payments;
    private final CashService cash;
    private final BackupService backups;
    private final AuditService audit;
    private final CurrentUser currentUser;
    private final Clock clock;

    public record Reason(@NotBlank @Size(max = 200) String reason) {
    }

    public record Confirmation(String confirm) {
    }

    @GetMapping("/payments")
    List<Map<String, Object>> payments(@RequestParam(required = false)
                                       @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        LocalDate day = date != null ? date : LocalDate.now(clock);
        List<Map<String, Object>> rows = jdbc.queryForList("select p.id, o.order_number as \"orderNumber\", p.amount, "
                        + "p.payment_method as method, p.status, coalesce(p.cancel_reason, '') as reason, "
                        + "p.paid_at as \"paidAt\" from payments p join orders o on o.id = p.order_id "
                        + "where (p.paid_at at time zone ?)::date = ?::date order by p.paid_at desc",
                clock.getZone().getId(), day.toString());
        rows.forEach(row -> row.put("paidAt", ((Timestamp) row.get("paidAt")).toInstant()));
        return rows;
    }

    @PostMapping("/payments/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(@PathVariable UUID id, @Valid @RequestBody Reason request) {
        payments.cancel(id, request.reason().trim());
    }

    @PostMapping("/cash-sessions/{id}/reopen")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reopen(@PathVariable UUID id, @Valid @RequestBody Reason request) {
        cash.reopen(id, request.reason().trim());
    }

    /** Une feuille CSV par table, dans un fichier ZIP. */
    @GetMapping("/export.zip")
    ResponseEntity<byte[]> export() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes, StandardCharsets.UTF_8)) {
            List<String> tables = jdbc.queryForList("select table_name from information_schema.tables where "
                    + "table_schema = 'public' and table_type = 'BASE TABLE' order by table_name", String.class);
            for (String table : tables) {
                if (SECRET_TABLES.contains(table)) {
                    continue;
                }
                zip.putNextEntry(new ZipEntry(table + ".csv"));
                Writer out = new OutputStreamWriter(zip, StandardCharsets.UTF_8);
                out.write('\uFEFF');
                // Le nom vient du catalogue de la base, jamais de l'utilisateur.
                jdbc.query("select * from \"" + table + "\"", (ResultSet rows) -> {
                    write(out, rows);
                    return null;
                });
                out.flush();
                zip.closeEntry();
            }
        }
        audit.log("DATA_EXPORT", null);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("application/zip")).body(bytes.toByteArray());
    }

    /** Efface les ventes, la caisse, les dépenses et les achats. Le catalogue et les comptes sont conservés. */
    @PostMapping("/reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reset(@RequestBody Confirmation request) {
        require(request, "EFFACER");
        BackupService.Backup backup = backups.create("avant-remise-a-zero");
        transaction.executeWithoutResult(status -> {
            jdbc.execute("truncate payments, stock_movements, order_items, orders, expenses, cash_sessions, "
                    + "purchase_order_items, purchase_orders, notification_reads, notifications, "
                    + "sync_operations, devices");
            jdbc.execute("alter table orders alter column order_number restart with 1");
            jdbc.update("update cafe_tables set status = 'AVAILABLE'");
            audit.log("DATA_RESET", "sauvegarde " + backup.name());
        });
    }

    @PostMapping("/backups/{name}/restore")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void restore(@PathVariable String name, @RequestBody Confirmation request) {
        require(request, "RESTAURER");
        // Lu avant : le compte peut ne plus exister après la restauration.
        String author = currentUser.get().getUsername();
        backups.restore(name);
        audit.log("BACKUP_RESTORE", name + " par " + author);
    }

    private static void require(Confirmation request, String word) {
        if (!word.equals(request.confirm())) {
            throw ApiException.badRequest("Confirmation attendue : " + word);
        }
    }

    private static void write(Writer out, ResultSet rows) throws SQLException {
        try {
            ResultSetMetaData meta = rows.getMetaData();
            List<Integer> columns = new ArrayList<>();
            for (int i = 1; i <= meta.getColumnCount(); i++) {
                if (!SECRET_COLUMNS.contains(meta.getColumnName(i))) {
                    columns.add(i);
                }
            }
            for (int i = 0; i < columns.size(); i++) {
                out.write((i == 0 ? "" : ";") + meta.getColumnName(columns.get(i)));
            }
            out.write("\r\n");
            while (rows.next()) {
                for (int i = 0; i < columns.size(); i++) {
                    out.write((i == 0 ? "" : ";") + cell(rows.getObject(columns.get(i))));
                }
                out.write("\r\n");
            }
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    static String cell(Object value) {
        if (value == null) {
            return "";
        }
        String text = value instanceof byte[] file ? Base64.getEncoder().encodeToString(file) : value.toString();
        // Un texte saisi ne doit pas être lu comme une formule par le tableur.
        if (value instanceof String && !text.isEmpty() && "=+-@".indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }
}
