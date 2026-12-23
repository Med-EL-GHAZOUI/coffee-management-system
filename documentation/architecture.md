# Architecture

Desktop (JavaFX) et Mobile (Flutter) → REST + WebSocket → Spring Boot → PostgreSQL.

## Backend (`backend/src/main/java/com/cafe`)

Un paquet par module. Les modules communiquent par événements Spring dans la même transaction
(`OrderEvent`, `LowStockEvent`, `CashClosed`) : le stock et les notifications s'abonnent aux commandes.

Les modules catalogue, commandes et paiements utilisent JPA avec services et DTO. Les modules de gestion
simples (stocks, fournisseurs, dépenses, rapports) utilisent `JdbcTemplate` directement, sans couche Mapper.

## Règles métier

- Les prix sont calculés par le serveur et figés dans `order_items`.
- Statuts : `PENDING → PREPARING → READY → SERVED → COMPLETED` ; `COMPLETED` exige le paiement.
- La table est libérée au paiement complet.
- Le stock est déduit quand la commande est entièrement payée. Il peut devenir négatif : la vente n'est pas bloquée.
- Encaisser des espèces exige une caisse ouverte.
- Un produit supprimé est archivé ; ventes et paiements ne sont jamais effacés.

## Hors ligne

Chaque commande porte un UUID créé par l'appareil ; chaque paiement une clé d'idempotence ; chaque opération
en attente un identifiant enregistré dans la même transaction que son effet (`/api/sync`).
Desktop et Mobile gardent la file dans SQLite. Une opération refusée reste visible avec son motif.

## Sécurité

JWT (15 min) + jeton de rafraîchissement à usage unique, BCrypt, permissions relues en base à chaque requête,
verrouillage après 5 échecs, journal d'audit.

L'API est en HTTP sur le réseau local. **Ne pas l'exposer sur Internet telle quelle** : passer par un VPN
ou un proxy HTTPS. L'application Android autorise le HTTP en clair pour le réseau local.
