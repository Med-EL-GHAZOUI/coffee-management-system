package com.cafe.system;

import com.cafe.users.User;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Réglages modifiables par le super administrateur. Relus en base : un changement prend effet immédiatement. */
@Component
@RequiredArgsConstructor
public class AppSettings {
    public static final String SYSTEM = "SYSTEM_MANAGE";
    /** Module → permission retirée aux autres comptes quand il est désactivé. */
    public static final Map<String, String> MODULES = Map.of("stock", "STOCK_MANAGE",
            "suppliers", "SUPPLIER_MANAGE", "expenses", "EXPENSE_MANAGE");

    private final JdbcTemplate jdbc;

    public Map<String, String> all() {
        Map<String, String> values = new HashMap<>();
        jdbc.query("select name, value from app_settings",
                row -> {
                    values.put(row.getString(1), row.getString(2));
                });
        return values;
    }

    public String get(String name, String fallback) {
        return jdbc.queryForList("select value from app_settings where name = ?", String.class, name)
                .stream().findFirst().orElse(fallback);
    }

    public void set(String name, String value) {
        jdbc.update("insert into app_settings(name, value) values (?,?) on conflict (name) "
                + "do update set value = excluded.value", name, value);
    }

    public boolean maintenance() {
        return Boolean.parseBoolean(get("maintenance", "false"));
    }

    public boolean enabled(String module) {
        return Boolean.parseBoolean(get("module." + module, "true"));
    }

    /** Permissions effectives : celles des rôles, moins les modules désactivés. */
    public Set<String> permissions(User user) {
        Set<String> permissions = user.permissionNames();
        if (!permissions.contains(SYSTEM)) {
            MODULES.forEach((module, permission) -> {
                if (permissions.contains(permission) && !enabled(module)) {
                    permissions.remove(permission);
                }
            });
        }
        return permissions;
    }
}
