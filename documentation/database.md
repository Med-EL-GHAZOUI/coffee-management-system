# Base de données

PostgreSQL 16. Le schéma est géré par Flyway : `backend/src/main/resources/db/migration` (V1 à V16).
Montants en `NUMERIC(12,2)`, quantités en `NUMERIC(12,3)`, dates en `TIMESTAMPTZ`, identifiants UUID.

| Migration | Tables |
|---|---|
| V2 | roles, permissions, role_permissions, users, user_roles, refresh_tokens, audit_logs |
| V3 | categories, products, product_variants, supplements |
| V4 | cafe_tables |
| V5 | orders, order_items |
| V6 | cash_registers, cash_sessions, payments |
| V7 | ingredients, recipes, recipe_items, stock_movements |
| V8 | suppliers, purchase_orders, purchase_order_items |
| V9 | expenses |
| V10 | notifications, notification_reads |
| V11 | devices, sync_operations |
| V12 | product_photos |
| V13 | carte du café (données : produits et suppléments) |
| V14 | rôle super administrateur (données) |
| V15 | colonne `users.deleted` |
| V16 | app_settings, permission `SYSTEM_MANAGE`, annulation de paiement, sessions |

V1 active l'extension `pgcrypto`.

## Relations principales

```mermaid
erDiagram
  categories ||--o{ products : classe
  products ||--o{ product_variants : decline
  cafe_tables ||--o{ orders : accueille
  users ||--o{ orders : saisit
  orders ||--|{ order_items : contient
  orders ||--o{ payments : regle
  cash_sessions ||--o{ payments : encaisse
  products ||--o{ recipes : compose
  recipes ||--|{ recipe_items : detaille
  ingredients ||--o{ recipe_items : utilise
  ingredients ||--o{ stock_movements : trace
  suppliers ||--o{ purchase_orders : recoit
  purchase_orders ||--|{ purchase_order_items : contient
```

Sauvegarde : le service `backup` écrit un dump par jour dans `database/backups/` (14 jours conservés).
Restauration : voir [Installation et exploitation](installation.md#6-sauvegarde-et-restauration).
