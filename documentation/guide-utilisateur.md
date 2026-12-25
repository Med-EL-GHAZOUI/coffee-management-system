# Guide d'utilisation

Le Desktop (PC) et le Mobile (téléphone) proposent le même menu. Chaque personne ne voit que les écrans
autorisés par son rôle.

## 1. Se connecter

Saisir le nom d'utilisateur et le mot de passe donnés par l'administrateur. Après **5 échecs**, le compte est
verrouillé **15 minutes**.

- **Mobile** : la session reste ouverte après fermeture de l'application.
- **Desktop** : il faut se reconnecter à chaque lancement.

Changer son mot de passe : **Paramètres → Mot de passe** (8 caractères minimum). Il faut ensuite se reconnecter
dès que la session en cours expire.

## 2. Rôles

| Action | Administrateur | Gérant | Caissier | Serveur | Responsable stock |
|---|:-:|:-:|:-:|:-:|:-:|
| Prendre une commande | ✓ | ✓ | ✓ | ✓ | |
| Faire avancer une commande | ✓ | ✓ | ✓ | ✓ | |
| Encaisser | ✓ | ✓ | ✓ | | |
| Ouvrir / fermer la caisse | ✓ | ✓ | ✓ | | |
| Annuler une commande | ✓ | ✓ | | | |
| Catalogue et tables | ✓ | ✓ | | | |
| Stocks, fournisseurs, achats | ✓ | ✓ | | | ✓ |
| Dépenses et rapports | ✓ | ✓ | | | |
| Employés | ✓ | | | | |

Les commandes et les tables sont visibles par tous.

## 3. Journée type

1. **Ouvrir la caisse** (Paramètres → Caisse) en indiquant le fond de départ. Sans caisse ouverte, on ne peut
   pas encaisser d'espèces.
2. Prendre les commandes au **Point de vente**.
3. Suivre leur avancement dans **Commandes**.
4. En fin de journée, **fermer la caisse** en saisissant les espèces comptées. L'application affiche l'écart
   avec le montant attendu (fond + ventes en espèces − dépenses payées par la caisse).

## 4. Vente

### Point de vente

1. Choisir la table.
2. Ajouter les produits (recherche ou catégories). Le bouton **Options** règle la taille, les suppléments et la
   note d'une ligne.
3. Terminer par :
   - **Envoyer en préparation** : la commande sera payée plus tard ;
   - **Encaisser en espèces** : la commande est créée et payée immédiatement.

### Commandes

Cycle d'une commande :

`En attente → En préparation → Prête → Servie → Terminée`

Une commande servie et entièrement payée passe automatiquement à « Terminée ».

Parcours en salle :

1. Le serveur envoie la commande en préparation.
2. Quand elle est « Servie », le gérant reçoit la notification « à encaisser ».
3. Le gérant appuie sur **Encaisser** : sur le Desktop, le ticket s'ouvre pour être imprimé.
4. Le serveur vérifie que le client a payé et que la table est vide, puis appuie sur **Table vide**.

| Action | Effet |
|---|---|
| Étape suivante | Fait avancer d'un cran (pas de retour en arrière) |
| Encaisser | Paiement en espèces, total ou partiel |
| Ticket | Affiche le ticket ; impression sur le Desktop, partage sur le Mobile |
| Changer de table | Déplace la commande |
| Fusionner | Ajoute les articles d'une autre commande, qui est alors annulée |
| Annuler | Motif obligatoire ; impossible dès qu'un paiement existe |

### Tables

Une table est **libre**, **occupée** ou **réservée**. Elle devient occupée à la commande. Une fois tout payé,
elle est marquée « Payée · à libérer » et ne redevient libre que lorsque le serveur appuie sur **Table vide**.
On peut aussi réserver une table libre.

## 5. Catalogue

- **Produits** : nom, catégorie, prix de vente, prix d'achat (pour le bénéfice estimé), prix promotionnel avec
  date de fin, tailles (ex. `Petit:0, Grand:5`), disponibilité et photo (JPEG ou PNG, 5 Mo maximum).
  Un produit supprimé est archivé : l'historique des ventes reste intact.
- **Recette** : ingrédients consommés par un produit, sous la forme `Café:0.018, Lait:0.2`. Le stock est
  déduit automatiquement quand la commande est entièrement payée.
- **Catégories** : nom et ordre d'affichage. Une catégorie utilisée ne peut pas être supprimée.
- **Suppléments** : nom, prix, actif ou non.
- **Config. tables** : numéro, zone, nombre de places. Une table occupée ne peut pas être supprimée.

## 6. Stock et achats

- **Stocks** : créer les ingrédients avec leur unité et leur seuil minimal. Un mouvement peut être une entrée,
  une sortie ou un inventaire (on saisit la quantité réellement comptée).
- Une alerte **stock faible** apparaît quand un ingrédient atteint son seuil. La vente n'est jamais bloquée,
  le stock peut donc devenir négatif.
- **Fournisseurs** : coordonnées.
- **Achats** : passer une commande fournisseur, puis **Réceptionner** (le stock augmente, une seule fois).
  On peut ensuite noter le numéro de facture et son paiement.

## 7. Gestion

- **Dépenses** : catégorie, description, montant, date. Cocher le paiement par la caisse pour le déduire du
  montant attendu.
- **Employés** (administrateur) : créer un compte, changer le rôle, désactiver, réinitialiser le mot de passe,
  supprimer. La suppression conserve l'historique ; un compte administrateur ne peut pas être supprimé.
- **Dashboard** : chiffre d'affaires du jour et de la veille, commandes en cours, tables, stocks faibles,
  meilleures ventes, évolution sur 7 jours.
- **Rapports** : période au choix, export **PDF** ou **Excel**.
  Le bénéfice est **estimé** : ventes − coût d'achat des produits vendus − dépenses.

## 8. Travailler hors ligne

Si le serveur devient injoignable après la connexion, le Point de vente continue d'enregistrer les commandes
et les paiements en espèces. Ils sont mis en file et envoyés au retour du réseau, sans doublon.

- Les autres actions (changer le statut depuis Commandes, gérer le catalogue, etc.) demandent le serveur.
- Une opération refusée par le serveur reste visible avec son motif dans **Paramètres → Synchronisation**
  (administrateur). On peut l'**abandonner** après vérification.
- Une opération mise en file est datée et attribuée au moment de son envoi.
- Ne pas se déconnecter tant que des opérations sont en attente : elles seraient envoyées au nom de la
  personne connectée ensuite.
