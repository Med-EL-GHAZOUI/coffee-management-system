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
4. Mobile : `cd mobile; flutter run`. Adresse du serveur : `http://<IP-du-PC>:8080`
   (`http://10.0.2.2:8080` depuis l'émulateur Android).

Si `CAFE_ADMIN_PASSWORD` est vide, un mot de passe aléatoire est écrit une fois dans les journaux de l'API.

## Tests

- `mvn -f backend/pom.xml test` (PostgreSQL embarqué, Docker inutile)
- `mvn -f desktop/pom.xml test`
- `cd mobile; flutter test`

## Branches

`main` ← `develop` ← une branche par module (`feature/…`), fusionnée avec `--no-ff` après ses tests.
