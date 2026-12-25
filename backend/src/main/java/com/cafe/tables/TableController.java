package com.cafe.tables;

import com.cafe.common.ApiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/tables")
@RequiredArgsConstructor
public class TableController {
    private final CafeTableRepository tables;

    public record TableRequest(@NotBlank String tableNumber, String area, @Positive int capacity) {
    }

    @GetMapping
    List<CafeTable> list() {
        return tables.findByArchivedFalseOrderByTableNumber();
    }

    @PostMapping
    @PreAuthorize("hasAuthority('TABLE_MANAGE')")
    @ResponseStatus(HttpStatus.CREATED)
    CafeTable create(@Valid @RequestBody TableRequest request) {
        return save(new CafeTable(), request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('TABLE_MANAGE')")
    CafeTable update(@PathVariable UUID id, @Valid @RequestBody TableRequest request) {
        return save(tables.findById(id).orElseThrow(() -> ApiException.notFound("Table")), request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('TABLE_MANAGE')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void delete(@PathVariable UUID id) {
        CafeTable table = locked(id);
        if (table.getStatus() == TableStatus.OCCUPIED) {
            throw ApiException.conflict("Table occupée");
        }
        table.setArchived(true);
    }

    @PostMapping("/{id}/reserve")
    @PreAuthorize("hasAuthority('ORDER_CREATE')")
    @Transactional
    public CafeTable reserve(@PathVariable UUID id) {
        return move(id, TableStatus.AVAILABLE, TableStatus.RESERVED);
    }

    @PostMapping("/{id}/release")
    @PreAuthorize("hasAuthority('ORDER_CREATE')")
    @Transactional
    public CafeTable release(@PathVariable UUID id) {
        return move(id, TableStatus.RESERVED, TableStatus.AVAILABLE);
    }

    /** Le serveur confirme que le client a payé et que la table est vide. */
    @PostMapping("/{id}/clear")
    @PreAuthorize("hasAuthority('ORDER_CREATE')")
    @Transactional
    public CafeTable clear(@PathVariable UUID id) {
        CafeTable table = locked(id);
        if (table.getStatus() == TableStatus.OCCUPIED && !table.isAwaitingClear()) {
            throw ApiException.conflict("Il reste une commande à encaisser sur cette table");
        }
        return move(id, TableStatus.OCCUPIED, TableStatus.AVAILABLE);
    }

    private CafeTable move(UUID id, TableStatus from, TableStatus to) {
        CafeTable table = locked(id);
        if (table.getStatus() != from) {
            throw ApiException.conflict("La table n'est pas " + from);
        }
        table.setStatus(to);
        return table;
    }

    private CafeTable locked(UUID id) {
        return tables.lock(id).orElseThrow(() -> ApiException.notFound("Table"));
    }

    private CafeTable save(CafeTable table, TableRequest request) {
        table.setTableNumber(request.tableNumber().trim());
        table.setArea(request.area());
        table.setCapacity(request.capacity());
        return tables.save(table);
    }
}
