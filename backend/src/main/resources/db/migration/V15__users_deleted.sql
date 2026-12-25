-- Un employé supprimé disparaît des listes ; la ligne reste pour l'historique (ventes, caisse, audit).
ALTER TABLE users ADD COLUMN deleted BOOLEAN NOT NULL DEFAULT FALSE;
