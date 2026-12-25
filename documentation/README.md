# Documentation — Coffee Management System (Dos Olivos)

Système de gestion d'un café : une API centrale, une caisse sur PC et une application sur téléphone.

| Je veux… | Lire |
|---|---|
| Utiliser l'application au café | [Guide d'utilisation](guide-utilisateur.md) |
| Installer, sauvegarder, dépanner | [Installation et exploitation](installation.md) |
| Comprendre le fonctionnement interne | [Architecture](architecture.md) |
| Appeler l'API | [API](api-documentation.md) |
| Connaître les données | [Base de données](database.md) |
| Savoir ce qui reste à faire | [État du projet](etat-du-projet.md) |

Les crédits des photos de produits sont dans [credits-photos.md](credits-photos.md).

## En bref

| Partie | Dossier | Technologies | Utilisateurs |
|---|---|---|---|
| Serveur (API) | `backend/` | Java 17, Spring Boot 3.5, PostgreSQL 16, Flyway | — |
| Caisse et administration | `desktop/` | JavaFX 21 | Caissier, gérant, administrateur |
| Application mobile | `mobile/` | Flutter, Riverpod, SQLite | Serveurs, gérant |
| Hébergement | `infrastructure/` | Docker Compose, Tailscale Funnel | Mainteneur |

Devise : MAD. Fuseau horaire : Africa/Casablanca. Interface en français.
