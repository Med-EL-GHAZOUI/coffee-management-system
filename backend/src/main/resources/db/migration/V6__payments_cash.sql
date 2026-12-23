CREATE TABLE cash_registers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(80) UNIQUE NOT NULL
);
INSERT INTO cash_registers(name) VALUES ('Caisse principale');
CREATE TABLE cash_sessions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    register_id UUID NOT NULL REFERENCES cash_registers(id),
    opened_by UUID NOT NULL REFERENCES users(id),
    opened_at TIMESTAMPTZ NOT NULL,
    opening_amount NUMERIC(12,2) NOT NULL CHECK (opening_amount >= 0),
    closed_by UUID REFERENCES users(id),
    closed_at TIMESTAMPTZ,
    counted_amount NUMERIC(12,2),
    expected_amount NUMERIC(12,2),
    difference NUMERIC(12,2)
);
CREATE UNIQUE INDEX uq_cash_session_open ON cash_sessions(register_id) WHERE closed_at IS NULL;
CREATE TABLE payments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id UUID NOT NULL REFERENCES orders(id),
    user_id UUID NOT NULL REFERENCES users(id),
    cash_session_id UUID REFERENCES cash_sessions(id),
    amount NUMERIC(12,2) NOT NULL CHECK (amount > 0),
    payment_method VARCHAR(30) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'VALIDATED',
    idempotency_key VARCHAR(80) NOT NULL UNIQUE,
    paid_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX idx_payments_order ON payments(order_id);
CREATE INDEX idx_payments_paid_at ON payments(paid_at);
CREATE INDEX idx_payments_session ON payments(cash_session_id);
