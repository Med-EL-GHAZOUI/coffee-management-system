package com.cafe.desktop.offline;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** SQLite local : cache du catalogue et file des opérations en attente, dans l'ordre de saisie. */
public class LocalStore implements AutoCloseable {
    private final Connection db;

    public record Pending(long sequence, String operationId, String type, String orderId, String payload,
                          String error) {
    }

    public LocalStore(Path file) {
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            db = DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath());
            try (Statement s = db.createStatement()) {
                s.execute("create table if not exists cache(name text primary key, content text not null)");
                s.execute("create table if not exists outbox(sequence integer primary key autoincrement, "
                        + "operation_id text unique not null, type text not null, order_id text, "
                        + "payload text not null, error text)");
                s.execute("create table if not exists device(id text not null)");
                s.execute("insert into device(id) select '" + UUID.randomUUID()
                        + "' where not exists (select 1 from device)");
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public static LocalStore defaultStore() {
        return new LocalStore(Path.of(System.getProperty("user.home"), ".cafe-manager", "local.db"));
    }

    public synchronized String deviceId() {
        try (Statement s = db.createStatement(); ResultSet r = s.executeQuery("select id from device")) {
            r.next();
            return r.getString(1);
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public synchronized void cache(String name, String content) {
        update("insert into cache(name, content) values (?,?) on conflict(name) do update set content = "
                + "excluded.content", name, content);
    }

    public synchronized String cached(String name) {
        try (PreparedStatement s = db.prepareStatement("select content from cache where name = ?")) {
            s.setString(1, name);
            try (ResultSet r = s.executeQuery()) {
                return r.next() ? r.getString(1) : null;
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public synchronized void enqueue(String type, String orderId, String payload) {
        update("insert into outbox(operation_id, type, order_id, payload) values (?,?,?,?)",
                UUID.randomUUID().toString(), type, orderId, payload);
    }

    public synchronized List<Pending> pending() {
        try (Statement s = db.createStatement();
             ResultSet r = s.executeQuery("select * from outbox order by sequence")) {
            List<Pending> rows = new ArrayList<>();
            while (r.next()) {
                rows.add(new Pending(r.getLong("sequence"), r.getString("operation_id"), r.getString("type"),
                        r.getString("order_id"), r.getString("payload"), r.getString("error")));
            }
            return rows;
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public synchronized void remove(String operationId) {
        update("delete from outbox where operation_id = ?", operationId);
    }

    public synchronized void reject(String operationId, String error) {
        update("update outbox set error = ? where operation_id = ?", error, operationId);
    }

    private void update(String sql, String... values) {
        try (PreparedStatement s = db.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) {
                s.setString(i + 1, values[i]);
            }
            s.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void close() {
        try {
            db.close();
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }
}
