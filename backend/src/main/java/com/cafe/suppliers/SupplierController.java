package com.cafe.suppliers;

import com.cafe.common.ApiException;
import com.cafe.inventory.MovementType;
import com.cafe.inventory.StockService;
import com.cafe.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@RestController
@RequestMapping("/api")
@PreAuthorize("hasAuthority('SUPPLIER_MANAGE')")
@RequiredArgsConstructor
public class SupplierController {
    private final JdbcTemplate jdbc;
    private final StockService stock;
    private final CurrentUser currentUser;

    public record SupplierRequest(@NotBlank String name, String phone, @Email String email, String address,
                                  boolean active) {
    }

    public record Line(@NotNull UUID ingredientId, @NotNull @Positive BigDecimal quantity,
                       @NotNull @PositiveOrZero BigDecimal unitPrice) {
    }

    public record PurchaseRequest(@NotNull UUID supplierId, @NotEmpty List<@Valid Line> items) {
    }

    public record Invoice(@NotBlank String invoiceNumber, boolean paid) {
    }

    @GetMapping("/suppliers")
    List<Map<String, Object>> suppliers() {
        return jdbc.queryForList("select id, name, phone, email, address, active from suppliers order by name");
    }

    @PostMapping("/suppliers")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, UUID> create(@Valid @RequestBody SupplierRequest r) {
        return Map.of("id", jdbc.queryForObject(
                "insert into suppliers(name, phone, email, address, active) values (?,?,?,?,?) returning id",
                UUID.class, r.name().trim(), r.phone(), r.email(), r.address(), r.active()));
    }

    @PutMapping("/suppliers/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void update(@PathVariable UUID id, @Valid @RequestBody SupplierRequest r) {
        if (jdbc.update("update suppliers set name=?, phone=?, email=?, address=?, active=? where id=?",
                r.name().trim(), r.phone(), r.email(), r.address(), r.active(), id) == 0) {
            throw ApiException.notFound("Fournisseur");
        }
    }

    @GetMapping("/purchases")
    List<Map<String, Object>> purchases() {
        return jdbc.queryForList("select p.id, s.name as supplier, p.status, p.total_amount as total, "
                + "p.invoice_number as \"invoiceNumber\", p.invoice_paid as \"invoicePaid\", "
                + "p.created_at as \"createdAt\", p.received_at as \"receivedAt\" "
                + "from purchase_orders p join suppliers s on s.id = p.supplier_id order by p.created_at desc limit 200");
    }

    @GetMapping("/purchases/{id}/items")
    List<Map<String, Object>> items(@PathVariable UUID id) {
        return jdbc.queryForList("select i.ingredient_id as \"ingredientId\", g.name, g.unit, i.quantity, "
                + "i.unit_price as \"unitPrice\" from purchase_order_items i "
                + "join ingredients g on g.id = i.ingredient_id where i.purchase_order_id = ?", id);
    }

    @PostMapping("/purchases")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, UUID> order(@Valid @RequestBody PurchaseRequest r) {
        BigDecimal total = r.items().stream().map(l -> l.quantity().multiply(l.unitPrice()))
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        UUID id = jdbc.queryForObject(
                "insert into purchase_orders(supplier_id, user_id, total_amount) values (?,?,?) returning id",
                UUID.class, r.supplierId(), currentUser.id(), total);
        r.items().forEach(l -> jdbc.update("insert into purchase_order_items"
                        + "(purchase_order_id, ingredient_id, quantity, unit_price) values (?,?,?,?)",
                id, l.ingredientId(), l.quantity(), l.unitPrice()));
        return Map.of("id", id);
    }

    /** La réception fait entrer la marchandise en stock, une seule fois. */
    @PostMapping("/purchases/{id}/receive")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void receive(@PathVariable UUID id) {
        close(id, "RECEIVED");
        jdbc.query("select ingredient_id, quantity from purchase_order_items where purchase_order_id = ? "
                        + "order by ingredient_id",
                        (rs, i) -> Map.entry(rs.getObject(1, UUID.class), rs.getBigDecimal(2)), id)
                .forEach(l -> stock.move(l.getKey(), l.getValue(), MovementType.PURCHASE, "Réception achat", null));
    }

    @PostMapping("/purchases/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void cancel(@PathVariable UUID id) {
        close(id, "CANCELLED");
    }

    @PutMapping("/purchases/{id}/invoice")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void invoice(@PathVariable UUID id, @Valid @RequestBody Invoice r) {
        if (jdbc.update("update purchase_orders set invoice_number = ?, invoice_paid = ? where id = ?",
                r.invoiceNumber(), r.paid(), id) == 0) {
            throw ApiException.notFound("Achat");
        }
    }

    private void close(UUID id, String status) {
        int updated = jdbc.update("update purchase_orders set status = ?, "
                + "received_at = case when ? = 'RECEIVED' then now() end where id = ? and status = 'ORDERED'",
                status, status, id);
        if (updated == 0) {
            throw ApiException.conflict("Achat introuvable ou déjà traité");
        }
    }
}
