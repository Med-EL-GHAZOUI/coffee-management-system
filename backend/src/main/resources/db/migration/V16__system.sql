-- Outils du super administrateur : une permission que lui seul détient.
INSERT INTO permissions(name) VALUES ('SYSTEM_MANAGE');
INSERT INTO role_permissions SELECT id, 'SYSTEM_MANAGE' FROM roles WHERE name = 'SUPER_ADMIN';

CREATE TABLE app_settings (
    name VARCHAR(50) PRIMARY KEY,
    value TEXT NOT NULL
);

-- Changer la génération invalide immédiatement les jetons d'accès déjà émis.
ALTER TABLE users ADD COLUMN session_epoch INTEGER NOT NULL DEFAULT 0;
-- Identifiant d'origine d'un employé supprimé, proposé à la restauration.
ALTER TABLE users ADD COLUMN deleted_username VARCHAR(100);

ALTER TABLE refresh_tokens ADD COLUMN user_agent VARCHAR(200);
ALTER TABLE refresh_tokens ADD COLUMN created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP;

-- Un paiement annulé reste en base, avec son motif.
ALTER TABLE payments ADD COLUMN cancel_reason TEXT;
ALTER TABLE payments ADD COLUMN cancelled_by UUID REFERENCES users(id);
ALTER TABLE payments ADD COLUMN cancelled_at TIMESTAMPTZ;
