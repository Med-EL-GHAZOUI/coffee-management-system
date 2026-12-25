package com.cafe.sync;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public final class SyncDtos {
    private SyncDtos() {
    }

    public enum OperationType {
        CREATE_ORDER, ADD_ITEMS, CHANGE_STATUS, PAY
    }

    public record Operation(@NotNull UUID operationId, @NotNull OperationType type, UUID orderId,
                            @NotNull JsonNode payload) {
    }

    public record Push(@NotNull UUID deviceId, @Size(max = 100) String deviceName,
                       @NotNull @Size(max = 500) List<@Valid Operation> operations) {
    }

    public enum Outcome {
        APPLIED, DUPLICATE, REJECTED
    }

    public record Result(UUID operationId, Outcome outcome, String error) {
    }
}
