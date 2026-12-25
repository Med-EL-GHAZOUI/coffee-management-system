package com.cafe.system;

import com.cafe.audit.AuditService;
import com.cafe.common.ApiException;
import com.cafe.users.Role;
import com.cafe.users.RoleRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;

/** Paramètres du café, modules, mode maintenance et droits des rôles. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class SettingsController {
    private static final String SUPER = "hasAuthority('SYSTEM_MANAGE')";
    private static final int MAX_LOGO = 512 * 1024;
    private static final List<String> EDITABLE_ROLES = List.of("ADMIN", "MANAGER", "CASHIER", "WAITER",
            "STOCK_KEEPER");

    private final AppSettings settings;
    private final RoleRepository roles;
    private final JdbcTemplate jdbc;
    private final AuditService audit;

    public record Cafe(String name, String address, String phone, String footer, String logo,
                       Map<String, Boolean> modules, boolean maintenance) {
    }

    public record Update(@NotBlank @Size(max = 40) String name, @NotNull @Size(max = 120) String address,
                         @NotNull @Size(max = 40) String phone, @NotNull @Size(max = 200) String footer,
                         @NotNull Map<String, Boolean> modules, boolean maintenance) {
    }

    public record RoleRights(String name, String description, Set<String> permissions) {
    }

    public record Rights(List<String> permissions, List<RoleRights> roles) {
    }

    public record NewRights(@NotNull Set<String> permissions) {
    }

    /** Lisible par tous les comptes : nom et logo affichés par les applications. */
    @GetMapping("/settings")
    public Cafe cafe() {
        Map<String, String> values = settings.all();
        Map<String, Boolean> modules = new TreeMap<>();
        AppSettings.MODULES.keySet().forEach(module -> modules.put(module,
                Boolean.parseBoolean(values.getOrDefault("module." + module, "true"))));
        return new Cafe(values.getOrDefault("name", "Dos Olivos"), values.getOrDefault("address", ""),
                values.getOrDefault("phone", ""), values.getOrDefault("footer", "Merci de votre visite"),
                values.get("logo"), modules, Boolean.parseBoolean(values.get("maintenance")));
    }

    @PutMapping("/system/settings")
    @PreAuthorize(SUPER)
    @Transactional
    public Cafe update(@Valid @RequestBody Update request) {
        if (!AppSettings.MODULES.keySet().containsAll(request.modules().keySet())) {
            throw ApiException.badRequest("Module inconnu");
        }
        settings.set("name", request.name().trim());
        settings.set("address", request.address().trim());
        settings.set("phone", request.phone().trim());
        settings.set("footer", request.footer().trim());
        request.modules().forEach((module, on) -> settings.set("module." + module, String.valueOf(on)));
        settings.set("maintenance", String.valueOf(request.maintenance()));
        audit.log("SETTINGS_UPDATE", "modules " + request.modules() + ", maintenance " + request.maintenance());
        return cafe();
    }

    @PutMapping("/system/logo")
    @PreAuthorize(SUPER)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void logo(InputStream body) throws IOException {
        byte[] data = body.readNBytes(MAX_LOGO + 1);
        boolean png = data.length > 8 && data[0] == (byte) 0x89 && data[1] == 'P' && data[2] == 'N';
        boolean jpeg = data.length > 3 && data[0] == (byte) 0xFF && data[1] == (byte) 0xD8;
        if (data.length > MAX_LOGO || !(png || jpeg)) {
            throw ApiException.badRequest("Logo JPEG ou PNG de 512 Ko maximum");
        }
        settings.set("logo", Base64.getEncoder().encodeToString(data));
        audit.log("LOGO_UPDATE", null);
    }

    @DeleteMapping("/system/logo")
    @PreAuthorize(SUPER)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void removeLogo() {
        jdbc.update("delete from app_settings where name = 'logo'");
        audit.log("LOGO_DELETE", null);
    }

    @GetMapping("/system/roles")
    @PreAuthorize(SUPER)
    @Transactional(readOnly = true)
    public Rights rights() {
        List<String> permissions = jdbc.queryForList("select name from permissions where name <> ? order by name",
                String.class, AppSettings.SYSTEM);
        List<RoleRights> list = roles.findByNameIn(EDITABLE_ROLES).stream()
                .sorted(Comparator.comparingInt(r -> EDITABLE_ROLES.indexOf(r.getName())))
                .map(r -> new RoleRights(r.getName(), r.getDescription(), new TreeSet<>(r.getPermissions())))
                .toList();
        return new Rights(permissions, list);
    }

    @PutMapping("/system/roles/{name}")
    @PreAuthorize(SUPER)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void setRights(@PathVariable String name, @Valid @RequestBody NewRights request) {
        if (!EDITABLE_ROLES.contains(name)) {
            throw ApiException.forbidden("Ce rôle n'est pas modifiable");
        }
        if (!rights().permissions().containsAll(request.permissions())) {
            throw ApiException.badRequest("Permission inconnue");
        }
        if (name.equals("ADMIN") && !request.permissions().contains("USER_MANAGE")) {
            throw ApiException.badRequest("L'administrateur doit garder la gestion des employés");
        }
        Role role = roles.findByNameIn(List.of(name)).get(0);
        role.getPermissions().clear();
        role.getPermissions().addAll(request.permissions());
        audit.log("ROLE_UPDATE", name + " " + new TreeSet<>(request.permissions()));
    }
}
