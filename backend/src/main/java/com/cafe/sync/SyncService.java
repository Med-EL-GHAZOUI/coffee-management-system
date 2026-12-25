package com.cafe.sync;

import com.cafe.common.ApiException;
import com.cafe.orders.OrderDtos;
import com.cafe.orders.OrderService;
import com.cafe.payments.PaymentController;
import com.cafe.payments.PaymentService;
import com.cafe.security.CurrentUser;
import com.cafe.sync.SyncDtos.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Rejoue les opérations faites hors ligne, dans l'ordre. Chaque opération et son identifiant sont
 * validés dans la même transaction : un renvoi ne peut pas l'appliquer deux fois. Une opération
 * refusée n'est pas mémorisée et pourra être renvoyée après correction.
 */
@Service
@RequiredArgsConstructor
public class SyncService {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private final OrderService orders;
    private final PaymentService payments;
    private final CurrentUser currentUser;
    private final ObjectMapper json;
    private final Validator validator;

    public List<Result> push(Push push) {
        UUID user = currentUser.id();
        jdbc.update("insert into devices(id, name, user_id) values (?,?,?) on conflict (id) do update "
                        + "set name = excluded.name, user_id = excluded.user_id, last_seen_at = now()",
                push.deviceId(), push.deviceName(), user);
        List<Result> results = new ArrayList<>();
        for (Operation operation : push.operations()) {
            results.add(apply(push.deviceId(), user, operation));
        }
        return results;
    }

    private Result apply(UUID device, UUID user, Operation op) {
        try {
            Boolean applied = transaction.execute(status -> {
                int inserted = jdbc.update("insert into sync_operations(id, device_id, user_id, operation_type, "
                                + "result_id) values (?,?,?,?,?) on conflict (id) do nothing",
                        op.operationId(), device, user, op.type().name(), op.orderId());
                if (inserted == 0) {
                    return false;
                }
                execute(op);
                return true;
            });
            return new Result(op.operationId(), Boolean.TRUE.equals(applied) ? Outcome.APPLIED : Outcome.DUPLICATE,
                    null);
        } catch (ApiException e) {
            return new Result(op.operationId(), Outcome.REJECTED, e.getMessage());
        } catch (DataAccessException e) {
            return new Result(op.operationId(), Outcome.REJECTED, "Données incohérentes");
        }
    }

    /** Les permissions des contrôleurs ne s'appliquent pas aux services : elles sont revérifiées ici. */
    private void execute(Operation op) {
        switch (op.type()) {
            case CREATE_ORDER -> {
                require("ORDER_CREATE");
                orders.create(read(op.payload(), OrderDtos.CreateOrder.class));
            }
            case ADD_ITEMS -> {
                require("ORDER_CREATE");
                orders.addItems(order(op), read(op.payload(), OrderDtos.AddItems.class));
            }
            case CHANGE_STATUS -> {
                require("ORDER_PREPARE");
                orders.changeStatus(order(op), read(op.payload(), OrderDtos.ChangeStatus.class).status());
            }
            case PAY -> {
                require("PAYMENT_PROCESS");
                var pay = read(op.payload(), PaymentController.PayRequest.class);
                payments.pay(order(op), pay.amount(), pay.method(), pay.idempotencyKey());
            }
        }
    }

    private static UUID order(Operation op) {
        if (op.orderId() == null) {
            throw ApiException.badRequest("orderId requis");
        }
        return op.orderId();
    }

    private void require(String permission) {
        if (!currentUser.has(permission)) {
            throw ApiException.forbidden("Permission manquante : " + permission);
        }
    }

    private <T> T read(JsonNode payload, Class<T> type) {
        try {
            T value = json.treeToValue(payload, type);
            var violations = validator.validate(value);
            if (!violations.isEmpty()) {
                var first = violations.iterator().next();
                throw ApiException.badRequest(first.getPropertyPath() + " : " + first.getMessage());
            }
            return value;
        } catch (JsonProcessingException e) {
            throw ApiException.badRequest("Contenu illisible");
        }
    }
}
