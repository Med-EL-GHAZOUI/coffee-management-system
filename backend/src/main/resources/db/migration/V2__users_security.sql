CREATE TABLE roles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(50) UNIQUE NOT NULL,
    description TEXT
);
CREATE TABLE permissions (
    name VARCHAR(50) PRIMARY KEY
);
CREATE TABLE role_permissions (
    role_id UUID NOT NULL REFERENCES roles(id),
    permission VARCHAR(50) NOT NULL REFERENCES permissions(name),
    PRIMARY KEY (role_id, permission)
);
CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    full_name VARCHAR(150) NOT NULL,
    username VARCHAR(100) UNIQUE NOT NULL,
    password_hash TEXT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    failed_logins INTEGER NOT NULL DEFAULT 0,
    locked_until TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE user_roles (
    user_id UUID NOT NULL REFERENCES users(id),
    role_id UUID NOT NULL REFERENCES roles(id),
    PRIMARY KEY (user_id, role_id)
);
CREATE TABLE refresh_tokens (
    token_hash VARCHAR(64) PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users(id),
    expires_at TIMESTAMPTZ NOT NULL,
    revoked BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE INDEX idx_refresh_tokens_user ON refresh_tokens(user_id);
CREATE TABLE audit_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID REFERENCES users(id),
    username VARCHAR(100),
    action VARCHAR(60) NOT NULL,
    details TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_audit_logs_created ON audit_logs(created_at);
CREATE INDEX idx_audit_logs_action ON audit_logs(action);

INSERT INTO permissions(name) VALUES
 ('USER_MANAGE'),('PRODUCT_MANAGE'),('TABLE_MANAGE'),('ORDER_CREATE'),('ORDER_PREPARE'),('ORDER_CANCEL'),
 ('ORDER_DISCOUNT'),('PAYMENT_PROCESS'),('CASH_MANAGE'),('STOCK_MANAGE'),('SUPPLIER_MANAGE'),
 ('EXPENSE_MANAGE'),('REPORT_VIEW');

INSERT INTO roles(name, description) VALUES
 ('ADMIN','Administrateur'),('MANAGER','Gérant'),('CASHIER','Caissier'),
 ('WAITER','Serveur'),('STOCK_KEEPER','Responsable stock');

INSERT INTO role_permissions SELECT r.id, p.name FROM roles r CROSS JOIN permissions p WHERE r.name = 'ADMIN';
INSERT INTO role_permissions SELECT r.id, p.name FROM roles r CROSS JOIN permissions p
  WHERE r.name = 'MANAGER' AND p.name <> 'USER_MANAGE';
INSERT INTO role_permissions SELECT r.id, p.name FROM roles r CROSS JOIN permissions p
  WHERE r.name = 'CASHIER' AND p.name IN ('ORDER_CREATE','ORDER_PREPARE','PAYMENT_PROCESS','CASH_MANAGE');
INSERT INTO role_permissions SELECT r.id, p.name FROM roles r CROSS JOIN permissions p
  WHERE r.name = 'WAITER' AND p.name IN ('ORDER_CREATE','ORDER_PREPARE');
INSERT INTO role_permissions SELECT r.id, p.name FROM roles r CROSS JOIN permissions p
  WHERE r.name = 'STOCK_KEEPER' AND p.name IN ('STOCK_MANAGE','SUPPLIER_MANAGE');
