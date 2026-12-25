package com.cafe.desktop.offline;

import com.cafe.desktop.services.ApiClient;
import com.cafe.desktop.services.OfflineException;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SyncEngineTest {
    @TempDir
    Path dir;

    @Test
    void keepsQueueWhenOfflineThenDropsAppliedAndKeepsRejected() {
        try (LocalStore store = new LocalStore(dir.resolve("t.db"))) {
            store.enqueue("CREATE_ORDER", "a", "{}");
            store.enqueue("PAY", "a", "{}");

            SyncEngine offline = new SyncEngine(store, body -> {
                throw new OfflineException(null);
            });
            assertThrows(OfflineException.class, offline::flush);
            assertEquals(2, store.pending().size());

            List<LocalStore.Pending> queue = store.pending();
            JsonNode answer = ApiClient.JSON.valueToTree(List.of(
                    Map.of("operationId", queue.get(0).operationId(), "outcome", "APPLIED"),
                    Map.of("operationId", queue.get(1).operationId(), "outcome", "REJECTED", "error", "caisse")));
            assertEquals(1, new SyncEngine(store, body -> answer).flush());
            assertEquals("caisse", store.pending().get(0).error());
        }
    }
}
