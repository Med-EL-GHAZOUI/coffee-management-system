# Coffee Management System

Gestion de café : backend Spring Boot, caisse Desktop JavaFX et application mobile Flutter.

| Dossier | Contenu |
|---|---|
| `backend/` | API REST + WebSocket (Java 17, Spring Boot 3.5, PostgreSQL 16, Flyway) |
| `desktop/` | Caisse et administration (JavaFX 21) |
| `mobile/` | Application employés / gérant (Flutter) |
| `infrastructure/` | Docker Compose, sauvegarde |
| `documentation/` | [Documentation](documentation/README.md) : utilisation, installation, architecture, API, données |

Devise : MAD. Fuseau : Africa/Casablanca.

## Aperçu

Captures de l'application avec des données de démonstration. Crédits des photos de produits :
[credits-photos.md](documentation/credits-photos.md).

### Caisse et administration (desktop)

| Connexion | Tableau de bord |
|---|---|
| <img src="documentation/captures/desktop/connexion.png" alt="Connexion"> | <img src="documentation/captures/desktop/tableau-de-bord.png" alt="Tableau de bord"> |
| **Point de vente** | **Commandes en cours** |
| <img src="documentation/captures/desktop/point-de-vente.png" alt="Point de vente"> | <img src="documentation/captures/desktop/commandes.png" alt="Commandes en cours"> |
| **Plan des tables** | **Produits** |
| <img src="documentation/captures/desktop/tables.png" alt="Plan des tables"> | <img src="documentation/captures/desktop/produits.png" alt="Produits"> |
| **Stocks** | **Employés** |
| <img src="documentation/captures/desktop/stocks.png" alt="Stocks"> | <img src="documentation/captures/desktop/employes.png" alt="Employés"> |

### Rapports PDF et Excel

Réservé aux comptes autorisés à consulter les rapports.

<img src="documentation/captures/rapports/etapes.png" alt="Les trois étapes sur la page Rapports">

1. **Ouvrir la page** : menu **Gestion → Rapports**.
2. **Choisir la période** : dates **Du** et **au** puis **Afficher**, ou **Aujourd'hui**, **7 jours**, **Ce mois**.
3. **Exporter** : **Export PDF** ou **Export Excel** (en haut à droite), puis choisir où enregistrer le fichier.

Ouvrir ensuite le fichier enregistré avec un lecteur PDF ou avec Excel.

| | PDF | Excel |
|---|---|---|
| Usage | Lire, imprimer, envoyer | Trier, filtrer, recalculer |
| Contenu | Indicateurs, points clés, ventes par jour, produits les plus vendus | Feuilles *Synthèse*, *Ventes par jour*, *Produits*, *Consommation* |

| Rapport PDF (page 1) | Rapport Excel (feuille Synthèse) |
|---|---|
| <img src="documentation/captures/rapports/pdf.png" alt="Rapport PDF"> | <img src="documentation/captures/rapports/excel.png" alt="Rapport Excel"> |

### Application mobile

| Connexion | Tableau de bord | Menu | Point de vente |
|---|---|---|---|
| <img src="documentation/captures/mobile/connexion.png" alt="Connexion" width="220"> | <img src="documentation/captures/mobile/tableau-de-bord.png" alt="Tableau de bord" width="220"> | <img src="documentation/captures/mobile/menu.png" alt="Menu" width="220"> | <img src="documentation/captures/mobile/point-de-vente.png" alt="Point de vente" width="220"> |

| Commandes | Tables | Rapports |  |
|---|---|---|---|
| <img src="documentation/captures/mobile/commandes.png" alt="Commandes" width="220"> | <img src="documentation/captures/mobile/tables.png" alt="Tables" width="220"> | <img src="documentation/captures/mobile/rapports.png" alt="Rapports" width="220"> |  |

Sur mobile, les boutons **Export PDF** et **Export Excel** sont en bas de la page **Rapports**.

## Démarrage

Prérequis : Java 17, Maven 3.9+, Docker Desktop, Flutter (mobile). Commandes PowerShell, depuis la racine.

1. Créer la configuration : `Copy-Item infrastructure/.env.example infrastructure/.env`, puis renseigner
   `DB_PASSWORD`, `JWT_SECRET` (32 caractères minimum) et `CAFE_ADMIN_PASSWORD`.
2. Lancer PostgreSQL, l'API et la sauvegarde : `docker compose -f infrastructure/docker-compose.yml up -d --build`
3. Desktop : `mvn -f desktop/pom.xml javafx:run` (compte `admin`).
4. Mobile : `cd mobile; flutter run`.

L'adresse du serveur est écrite dans le code des deux applications : voir
[Installation](documentation/installation.md#3-adresse-du-serveur-et-accès-à-distance).

Si `CAFE_ADMIN_PASSWORD` est vide, un mot de passe aléatoire est écrit une fois dans les journaux de l'API.

## Super administrateur (maintenance)

Compte `superadmin`, réservé à la personne qui maintient l'application : tous les droits, dont le journal
d'audit (`/api/audit`). Les autres comptes, `admin` compris, ne peuvent ni le modifier ni le désactiver.

1. Dans `infrastructure/.env`, renseigner `CAFE_SUPERADMIN_PASSWORD` (12 caractères minimum).
2. `docker compose -f infrastructure/docker-compose.yml up -d --build`

Le compte est créé une seule fois ; changer ensuite la variable ne change pas son mot de passe.

Sur le desktop, ce compte dispose en plus de trois groupes de menu :

| Menu | Pages |
|---|---|
| Maintenance | Journal d'audit, état du système et sauvegardes, sécurité des comptes |
| Application | Droits des rôles, paramètres du café, modules, mode maintenance |
| Corrections | Annuler un paiement, rouvrir une caisse, restaurer un employé, export et remise à zéro |

## Accès à distance (Tailscale Funnel)

Le PC serveur reçoit une adresse publique `https://cafe.<votre-réseau>.ts.net` ; les téléphones n'installent rien.

1. Créer un compte sur <https://login.tailscale.com>.
2. Dans la console : page **DNS**, activer *MagicDNS* et *HTTPS Certificates* ; page **Access controls**,
   section *Funnel*, **Add Funnel to policy**.
3. Page **Settings → Keys**, **Generate auth key**.
4. Dans `infrastructure/.env` (jamais dans Git), ajouter `COMPOSE_PROFILES=distance` et `TS_AUTHKEY=<la clé>`.
5. `docker compose -f infrastructure/docker-compose.yml up -d`
6. Desktop → Paramètres → **Accès à distance** : vérifier l'adresse publique, qui doit être celle écrite
   dans les applications. La première mise en ligne peut prendre 10 minutes.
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
