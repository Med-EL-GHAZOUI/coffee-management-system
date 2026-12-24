# Coffee Management System

Gestion de café : backend Spring Boot, caisse Desktop JavaFX et application mobile Flutter.

| Dossier | Contenu |
|---|---|
| `backend/` | API REST + WebSocket (Java 17, Spring Boot 3.5, PostgreSQL 16, Flyway) |
| `desktop/` | Caisse et administration (JavaFX 21) |
| `mobile/` | Application employés / gérant (Flutter) |
| `infrastructure/` | Docker Compose, sauvegarde |
| `documentation/` | Architecture, base de données, API |

Devise : MAD. Fuseau : Africa/Casablanca.

## Démarrage

Prérequis : Java 17, Maven 3.9+, Docker Desktop, Flutter (mobile). Commandes PowerShell, depuis la racine.

1. Créer la configuration : `Copy-Item infrastructure/.env.example infrastructure/.env`, puis renseigner
   `DB_PASSWORD`, `JWT_SECRET` (32 caractères minimum) et `CAFE_ADMIN_PASSWORD`.
2. Lancer PostgreSQL, l'API et la sauvegarde : `docker compose -f infrastructure/docker-compose.yml up -d --build`
3. Desktop : `mvn -f desktop/pom.xml javafx:run` (compte `admin`).
4. Mobile : `cd mobile; flutter run`. L'adresse du serveur est fixée dans `mobile/lib/main.dart`
   (`serverUrl`, accès Tailscale Funnel).

Si `CAFE_ADMIN_PASSWORD` est vide, un mot de passe aléatoire est écrit une fois dans les journaux de l'API.

## Super administrateur (maintenance)

Compte `superadmin`, réservé à la personne qui maintient l'application : tous les droits, dont le journal
d'audit (`/api/audit`). Les autres comptes, `admin` compris, ne peuvent ni le modifier ni le désactiver.

1. Dans `infrastructure/.env`, renseigner `CAFE_SUPERADMIN_PASSWORD` (12 caractères minimum).
2. `docker compose -f infrastructure/docker-compose.yml up -d --build`

Le compte est créé une seule fois ; changer ensuite la variable ne change pas son mot de passe.

## Accès à distance (Tailscale Funnel)

Le PC serveur reçoit une adresse publique `https://cafe.<votre-réseau>.ts.net` ; les téléphones n'installent rien.

1. Créer un compte sur <https://login.tailscale.com>.
2. Dans la console : page **DNS**, activer *MagicDNS* et *HTTPS Certificates* ; page **Access controls**,
   section *Funnel*, **Add Funnel to policy**.
3. Page **Settings → Keys**, **Generate auth key**.
4. Dans `infrastructure/.env` (jamais dans Git), ajouter `COMPOSE_PROFILES=distance` et `TS_AUTHKEY=<la clé>`.
5. `docker compose -f infrastructure/docker-compose.yml up -d`
6. Desktop → Paramètres → **Accès à distance** : copier l'adresse et la saisir sur le téléphone.
   La première mise en ligne peut prendre 10 minutes.
7. Page **Machines**, menu du PC « cafe », **Disable key expiry** pour éviter les reconnexions.

L'API est alors accessible à tout Internet : utiliser des mots de passe longs, surtout pour `admin`
(un compte est verrouillé 15 minutes après 5 échecs). Pour couper l'accès, vider `COMPOSE_PROFILES` puis
`docker compose -p cafe rm -sf tailscale`.

## Tests

- `mvn -f backend/pom.xml test` (PostgreSQL embarqué, Docker inutile)
- `mvn -f desktop/pom.xml test`
- `cd mobile; flutter test`

## Branches

`main` ← `develop` ← une branche par module (`feature/…`), fusionnée avec `--no-ff` après ses tests.
