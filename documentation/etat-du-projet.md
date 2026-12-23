# État du projet

## Réalisé
Authentification et rôles, produits/catégories/variantes/suppléments, tables, commandes, paiements partiels,
caisse, tickets, stocks et recettes, fournisseurs et achats, dépenses, tableau de bord, rapports PDF/Excel,
notifications, synchronisation hors ligne, application Desktop, application Mobile.

## Pas encore fait
- Présences et horaires des employés.
- Documentation Swagger / OpenAPI, diagrammes UML.
- Installateur Windows `.exe` (jpackage) et APK de production signé.
- Notifications temps réel sur le Desktop (le Desktop actualise à la demande).
- Envoi de photos de produits (seule une URL d'image est prise en charge).
- Remise, suppléments et notes depuis le mobile.
- QR code menu, commande client, multi-cafés, prévisions IA.

## Limites connues
- Le Desktop et le Mobile exigent le serveur pour se connecter : le mode hors ligne couvre une coupure
  après connexion.
- Une opération hors ligne est attribuée à l'utilisateur connecté au moment de l'envoi, et datée de l'envoi.
- La consommation d'ingrédients des suppléments n'est pas suivie.
- Non vérifié : image Docker et `docker compose up` (Docker Desktop arrêté), application mobile sur
  un téléphone, impression sur une imprimante réelle.
