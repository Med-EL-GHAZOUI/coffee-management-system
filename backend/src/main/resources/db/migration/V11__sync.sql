CREATE TABLE devices (
    id UUID PRIMARY KEY,
    name VARCHAR(100),
    user_id UUID NOT NULL REFERENCES users(id),
    last_seen_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE sync_operations (
    id UUID PRIMARY KEY,
    device_id UUID NOT NULL REFERENCES devices(id),
    user_id UUID NOT NULL REFERENCES users(id),
    operation_type VARCHAR(30) NOT NULL,
    result_id UUID,
    applied_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_sync_operations_device ON sync_operations(device_id);
