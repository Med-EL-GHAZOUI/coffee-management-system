# État du projet

## Réalisé
Authentification et rôles, produits/catégories/variantes/suppléments, photos de produits, tables, commandes, paiements partiels,
caisse, tickets, stocks et recettes, fournisseurs et achats, dépenses, tableau de bord, rapports PDF/Excel,
notifications, synchronisation hors ligne, application Desktop, application Mobile.
Le Mobile reprend le design, le menu et les écrans du Desktop (point de vente, tables, catalogue, stock et
achats, gestion, rapports, paramètres).

## Pas encore fait
- Présences et horaires des employés.
- Documentation Swagger / OpenAPI, diagrammes UML.
- Installateur Windows `.exe` (jpackage) et APK de production signé.
- Notifications temps réel sur le Desktop (le Desktop actualise à la demande).
- Remise depuis le mobile.
- QR code menu, commande client, multi-cafés, prévisions IA.

## Limites connues
- Le Desktop et le Mobile exigent le serveur pour se connecter : le mode hors ligne couvre une coupure
  après connexion.
- Une opération hors ligne est attribuée à l'utilisateur connecté au moment de l'envoi, et datée de l'envoi.
- La consommation d'ingrédients des suppléments n'est pas suivie.
- Non vérifié : image Docker et `docker compose up` (Docker Desktop arrêté), application mobile sur
  un téléphone, impression sur une imprimante réelle.
