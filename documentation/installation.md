# Installation et exploitation

Commandes PowerShell, à lancer depuis la racine du projet.

## Prérequis

Java 17 (JDK), Maven 3.9+, Docker Desktop. Flutter (SDK Dart 3.11+) et le SDK Android pour le mobile.

## 1. Configurer

```powershell
Copy-Item infrastructure/.env.example infrastructure/.env
```

| Variable | Rôle | Obligatoire |
|---|---|---|
| `DB_PASSWORD` | Mot de passe PostgreSQL | Oui |
| `JWT_SECRET` | Signature des jetons, 32 caractères minimum | Oui |
| `CAFE_ADMIN_PASSWORD` | Mot de passe initial du compte `admin` | Non (généré et écrit dans les journaux) |
| `CAFE_SUPERADMIN_PASSWORD` | Compte `superadmin`, 12 caractères minimum | Non |
| `DB_USER`, `DB_PORT`, `API_PORT` | Valeurs par défaut : `cafe`, `5433`, `8080` | Non |
| `COMPOSE_PROFILES`, `TS_AUTHKEY` | Accès à distance | Pour les applications, voir ci-dessous |

Un mot de passe contenant `$` doit être entouré d'apostrophes. Ne jamais mettre `.env` dans Git.

`admin` n'est créé que si la base ne contient aucun utilisateur. Changer ensuite une variable de mot de passe
ne modifie pas un compte existant.

## 2. Démarrer le serveur

```powershell
docker compose -f infrastructure/docker-compose.yml up -d --build
```

Services : `postgres` (port 5433, local uniquement), `backend` (port 8080), `backup`, et `tailscale` si le
profil `distance` est activé. Vérification : ouvrir `http://localhost:8080/api/health`.

## 3. Adresse du serveur et accès à distance

**L'adresse du serveur est écrite dans le code des deux applications.** Elles utilisent une adresse Tailscale
Funnel en HTTPS, au café comme à distance. Pour une autre installation, la modifier puis recompiler :

| Application | Fichier | Constante |
|---|---|---|
| Desktop | `desktop/src/main/java/com/cafe/desktop/services/ApiClient.java` | `SERVER_URL` |
| Mobile | `mobile/lib/main.dart` | `serverUrl` |

Activer Tailscale Funnel sur le PC serveur :

1. Créer un compte sur <https://login.tailscale.com>.
2. Page **DNS** : activer *MagicDNS* et *HTTPS Certificates*.
3. Page **Access controls**, section *Funnel* : **Add Funnel to policy**.
4. Page **Settings → Keys** : **Generate auth key**.
5. Dans `infrastructure/.env` : `COMPOSE_PROFILES=distance` et `TS_AUTHKEY=<la clé>`.
6. Relancer `docker compose -f infrastructure/docker-compose.yml up -d`.
7. Page **Machines**, PC « cafe » : **Disable key expiry**.

La première mise en ligne peut prendre 10 minutes. Sur le PC serveur, **Paramètres → Accès à distance**
(Desktop) affiche l'adresse publique et son état.

L'API est alors accessible depuis tout Internet : utiliser des mots de passe longs. Pour couper l'accès, vider
`COMPOSE_PROFILES` puis :

```powershell
docker compose -p cafe rm -sf tailscale
```

Les applications ne joindront alors plus le serveur.

## 4. Caisse (Desktop)

Lancer en développement :

```powershell
mvn -f desktop/pom.xml javafx:run
```

Construire un exécutable Windows avec Java inclus :

```powershell
powershell -File desktop/build-exe.ps1
```

Résultat : `desktop/target/dist/CafeManager/CafeManager.exe` et une archive `.zip` à copier sur les autres PC.
La file hors ligne est stockée dans `%USERPROFILE%\.cafe-manager\local.db`.

## 5. Application mobile (Android)

```powershell
cd mobile; flutter run
```

```powershell
cd mobile; flutter build apk --release
```

L'APK est actuellement signé avec la clé de débogage : configurer une clé de production avant de le diffuser.

## 6. Sauvegarde et restauration

Le service `backup` écrit un dump par jour (et à chaque démarrage) dans `database/backups/`, conservé 14 jours.
**Copier régulièrement ces fichiers hors du PC.**

Restaurer (remplace les données actuelles) : desktop, compte `superadmin` → **Système** → choisir la sauvegarde →
**Restaurer**. La base actuelle est sauvegardée avant, et un échec ne change rien.

Si l'API ne démarre plus, restaurer à la main : arrêter l'API, restaurer, redémarrer. Remplacer `<fichier>` par le
nom du dump.

```powershell
docker compose -f infrastructure/docker-compose.yml stop backend
```

```powershell
docker compose -f infrastructure/docker-compose.yml exec backup sh -c "psql -h postgres -U cafe -d cafe -c 'drop schema public cascade; create schema public' && pg_restore -h postgres -U cafe -d cafe --no-owner /backups/<fichier>"
```

```powershell
docker compose -f infrastructure/docker-compose.yml start backend
```

## 7. Tests

```powershell
mvn -f backend/pom.xml test
```

```powershell
mvn -f desktop/pom.xml test
```

```powershell
cd mobile; flutter test
```

Les tests du backend utilisent un PostgreSQL embarqué : Docker n'est pas nécessaire.

## 8. Dépannage

| Symptôme | À vérifier |
|---|---|
| Docker Compose refuse de démarrer | `DB_PASSWORD` et `JWT_SECRET` renseignés dans `.env` |
| L'API s'arrête au démarrage | `JWT_SECRET` d'au moins 32 octets ; `logs backend` |
| Mot de passe `admin` inconnu au premier démarrage | `logs backend` |
| « Compte verrouillé » | Attendre 15 minutes |
| Application « hors ligne » | `http://localhost:8080/api/health`, puis l'adresse publique et Internet |
| « Ouvrez la caisse… » | Paramètres → Caisse → Ouvrir |

Journaux de l'API :

```powershell
docker compose -f infrastructure/docker-compose.yml logs backend
```

## 9. Contribution

Branches : `main` ← `develop` ← une branche par module (`feature/…`), fusionnée avec `--no-ff` après ses tests.
