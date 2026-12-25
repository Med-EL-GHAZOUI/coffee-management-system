INSERT INTO roles(name, description) VALUES ('SUPER_ADMIN','Super administrateur');
INSERT INTO role_permissions SELECT r.id, p.name FROM roles r CROSS JOIN permissions p WHERE r.name = 'SUPER_ADMIN';
