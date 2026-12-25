# Architecture

```mermaid
flowchart LR
  D[Desktop JavaFX<br/>+ file SQLite] -->|HTTPS REST| F[Tailscale Funnel]
  M[Mobile Flutter<br/>+ file SQLite] -->|HTTPS REST + WebSocket| F
  F --> B[API Spring Boot]
  B --> P[(PostgreSQL)]
  S[Service backup] --> P
```

Le serveur est la seule source de vérité : il calcule les prix, vérifie les permissions et écrit les données.

## Backend (`backend/src/main/java/com/cafe`)

| Paquet | Responsabilité |
|---|---|
| `auth`, `users`, `security`, `audit` | Connexion, comptes, rôles, journal |
| `catalog`, `tables` | Catégories, produits, photos, suppléments, tables |
| `orders`, `payments` | Commandes, paiements, caisse, tickets |
| `inventory`, `suppliers`, `expenses` | Stock, recettes, achats, dépenses |
| `reports` | Tableau de bord, synthèses, export PDF (OpenPDF) et Excel (POI) |
| `notifications` | Alertes et diffusion WebSocket |
| `sync` | Rejeu des opérations hors ligne |
| `common`, `config` | Erreurs, horloge |

Les modules communiquent par événements Spring dans la même transaction (`OrderEvent`, `LowStockEvent`,
`CashClosed`) : le stock et les notifications s'abonnent aux commandes.

Catalogue, commandes et paiements utilisent JPA avec services et DTO. Stocks, fournisseurs, dépenses et rapports
utilisent `JdbcTemplate` directement.

## Desktop (`desktop/src/main/java/com/cafe/desktop`)

`navigation` (connexion, menu), `controllers` (écrans), `components` (tableau CRUD, éléments d'interface),
`services` (client REST), `offline` (file SQLite et synchronisation).

## Mobile (`mobile/lib`)

`features` (un dossier par écran), `services` (REST et WebSocket), `database` (cache et file SQLite),
`synchronization`, `providers` (Riverpod), `core` (thème, widgets communs).

Le jeton de rafraîchissement est gardé dans le stockage sécurisé du téléphone. Le Desktop garde ses jetons en
mémoire seulement.

## Règles métier

- Les prix sont calculés par le serveur et figés dans `order_items`.
- Statuts : `PENDING → PREPARING → READY → SERVED → COMPLETED`, un pas à la fois ; `COMPLETED` exige le paiement.
  `CANCELLED` n'est possible que sans paiement.
- La table est libérée quand aucune commande ouverte et impayée ne l'occupe.
- Le stock est déduit quand la commande est entièrement payée. La recette d'une variante l'emporte sur celle du
  produit. Le stock peut devenir négatif : la vente n'est pas bloquée.
- Encaisser des espèces exige une caisse ouverte.
- Les journées des rapports sont découpées à l'heure de Casablanca.
- Un produit ou une table supprimé est archivé, un employé supprimé est masqué ; ventes et paiements ne sont
  jamais effacés.

## Hors ligne et idempotence

Chaque commande porte un UUID créé par l'appareil, chaque paiement une clé d'idempotence, chaque opération en
attente un identifiant enregistré dans la même transaction que son effet (`/api/sync`). Un renvoi n'applique
donc rien deux fois. Une opération refusée reste chez le client avec son motif.

## Sécurité

- Mots de passe hachés avec BCrypt ; verrouillage de 15 minutes après 5 échecs.
- Jeton d'accès JWT de 15 minutes, jeton de rafraîchissement de 14 jours à usage unique (seul son empreinte
  SHA-256 est stockée).
- Permissions relues en base à chaque requête : une désactivation prend effet immédiatement.
- Journal d'audit ; les traces du compte `superadmin` ne sont visibles que par lui.
- Le backend parle HTTP ; le HTTPS public est assuré par Tailscale Funnel. Le port 8080 reste ouvert sur le
  réseau local en HTTP : le protéger avec le pare-feu si ce réseau n'est pas sûr.
