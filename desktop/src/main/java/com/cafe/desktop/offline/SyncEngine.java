package com.cafe.desktop.offline;

import com.cafe.desktop.services.ApiClient;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

/** Envoie la file au serveur. Sans danger à relancer : le serveur ignore les opérations déjà reçues. */
public class SyncEngine {
    private static final int BATCH = 500;

    private final LocalStore store;
    private final UnaryOperator<Object> transport;

    public SyncEngine(LocalStore store, ApiClient api) {
        this(store, body -> api.post("/api/sync", body));
    }

    SyncEngine(LocalStore store, UnaryOperator<Object> transport) {
        this.store = store;
        this.transport = transport;
    }

    /** @return le nombre d'opérations encore en attente (refusées comprises) */
    public synchronized int flush() {
        List<LocalStore.Pending> pending = store.pending();
        if (pending.isEmpty()) {
            return 0;
        }
        List<Map<String, Object>> operations = new ArrayList<>();
        for (LocalStore.Pending p : pending.subList(0, Math.min(BATCH, pending.size()))) {
            Map<String, Object> operation = new LinkedHashMap<>();
            operation.put("operationId", p.operationId());
            operation.put("type", p.type());
            operation.put("orderId", p.orderId());
            operation.put("payload", read(p.payload()));
            operations.add(operation);
        }
        JsonNode results = (JsonNode) transport.apply(Map.of("deviceId", store.deviceId(),
                "deviceName", "Desktop", "operations", operations));
        for (JsonNode result : results) {
            String id = result.get("operationId").asText();
            if (result.get("outcome").asText().equals("REJECTED")) {
                store.reject(id, result.path("error").asText());
            } else {
                store.remove(id);
            }
        }
        return store.pending().size();
    }

    private static JsonNode read(String payload) {
        try {
            return ApiClient.JSON.readTree(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
