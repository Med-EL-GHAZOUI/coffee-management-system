# API

Base locale : `http://<serveur>:8080`. Corps en JSON. En-tête `Authorization: Bearer <accessToken>`, sauf pour
`/api/auth/login`, `/api/auth/refresh` et `/api/health`.

## Erreurs

Format `ProblemDetail` ; le message français est dans `detail`. Codes : `400` donnée invalide, `401` non
authentifié, `403` permission manquante, `404` introuvable, `409` conflit avec l'état actuel.

## Authentification

| Méthode | Chemin | Corps / remarque |
|---|---|---|
| POST | `/api/auth/login` | `{username, password}` → `accessToken`, `refreshToken`, `expiresInSeconds`, `user` |
| POST | `/api/auth/refresh` | `{refreshToken}` (usage unique) |
| POST | `/api/auth/logout` | Révoque les jetons de rafraîchissement |
| POST | `/api/auth/password` | `{currentPassword, newPassword}` |
| GET | `/api/auth/me` | Utilisateur courant |
| GET | `/api/health` | État du serveur |

## Utilisateurs et audit — `USER_MANAGE`

| Méthode | Chemin | Corps / remarque |
|---|---|---|
| GET | `/api/users` | Sans le super administrateur ni les supprimés |
| POST | `/api/users` | `{fullName, username, password, roles}` |
| PUT | `/api/users/{id}` | `{fullName, active, roles, newPassword?}` |
| DELETE | `/api/users/{id}` | Refusé pour un administrateur |
| GET | `/api/audit` | Journal, 100 par page (`page`) |
| GET | `/api/audit/logins` | Connexions et déconnexions |

Rôles : `ADMIN`, `MANAGER`, `CASHIER`, `WAITER`, `STOCK_KEEPER` (et `SUPER_ADMIN`, unique).

## Super administrateur — `SYSTEM_MANAGE`

| Méthode | Chemin | Corps / remarque |
|---|---|---|
| GET | `/api/system/audit` | `user`, `from`, `to` ; 500 lignes max |
| GET | `/api/system/status` | Version, base, disque, dernière sauvegarde |
| GET, POST | `/api/system/backups` | Liste, sauvegarde immédiate |
| GET | `/api/system/backups/{nom}` | Téléchargement |
| POST | `/api/system/backups/{nom}/restore` | `{confirm: "RESTAURER"}` |
| GET | `/api/system/accounts` | Comptes et appareils connectés |
| POST | `/api/system/accounts/{id}/unlock`, `/disconnect` | |
| POST | `/api/system/accounts/{id}/password` | `{newPassword}` |
| GET | `/api/system/deleted-users` | |
| POST | `/api/system/deleted-users/{id}/restore` | `{username, password}` |
| GET | `/api/system/roles` | |
| PUT | `/api/system/roles/{rôle}` | `{permissions}` |
| PUT | `/api/system/settings` | `{name, address, phone, footer, modules, maintenance}` |
| PUT, DELETE | `/api/system/logo` | Corps brut, JPEG ou PNG, 512 Ko max |
| GET | `/api/system/payments` | `date` |
| POST | `/api/system/payments/{id}/cancel` | `{reason}` ; espèces : sa caisse doit être ouverte |
| POST | `/api/system/cash-sessions/{id}/reopen` | `{reason}` ; dernière caisse seulement |
| GET | `/api/system/export.zip` | Un CSV par table, sans mots de passe ni jetons |
| POST | `/api/system/reset` | `{confirm: "EFFACER"}` ; sauvegarde préalable |

`GET /api/settings` (tout compte connecté) : nom, coordonnées, logo, modules, maintenance.
En mode maintenance, les autres comptes reçoivent `503`.

## Catalogue

Lecture ouverte à tout utilisateur connecté ; écriture : `PRODUCT_MANAGE`.

| Méthode | Chemin | Corps |
|---|---|---|
| GET, POST | `/api/categories` | `{name, position, active}` |
| PUT, DELETE | `/api/categories/{id}` | |
| GET, POST | `/api/products` | `{categoryId, name, description, salePrice, purchasePrice, promoPrice, promoUntil, imageUrl, available, variants:[{id?, name, priceDelta, active}]}` |
| PUT, DELETE | `/api/products/{id}` | La suppression archive |
| GET, PUT, DELETE | `/api/products/{id}/photo` | Corps brut `application/octet-stream`, JPEG ou PNG, 5 Mo max |
| GET, POST | `/api/supplements` | `{name, price, active}` |
| PUT | `/api/supplements/{id}` | |

## Tables

| Méthode | Chemin | Permission | Corps |
|---|---|---|---|
| GET | `/api/tables` | connecté | |
| POST | `/api/tables` | `TABLE_MANAGE` | `{tableNumber, area, capacity}` |
| PUT, DELETE | `/api/tables/{id}` | `TABLE_MANAGE` | |
| POST | `/api/tables/{id}/reserve`, `/release` | `ORDER_CREATE` | |
| POST | `/api/tables/{id}/clear` | `ORDER_CREATE` | Table vide après paiement ; `409` s'il reste à encaisser |

## Commandes

| Méthode | Chemin | Permission | Corps |
|---|---|---|---|
| GET | `/api/orders/open` | connecté | Commandes en cours |
| GET | `/api/orders?date=AAAA-MM-JJ` | connecté | Historique d'un jour |
| GET | `/api/orders/{id}` | connecté | |
| POST | `/api/orders` | `ORDER_CREATE` | voir ci-dessous |
| POST | `/api/orders/{id}/items` | `ORDER_CREATE` | `{items}` |
| DELETE | `/api/orders/{id}/items/{itemId}` | `ORDER_CREATE` (`ORDER_CANCEL` si la préparation a commencé) | |
| POST | `/api/orders/{id}/status` | `ORDER_PREPARE` | `{status}` |
| POST | `/api/orders/{id}/cancel` | `ORDER_CANCEL` | `{reason}` |
| POST | `/api/orders/{id}/discount` | `ORDER_DISCOUNT` | `{amount}` |
| POST | `/api/orders/{id}/transfer` | `ORDER_CREATE` | `{tableId}` |
| POST | `/api/orders/{id}/merge` | `ORDER_CREATE` | `{sourceOrderId}` |

```json
{
  "id": "uuid facultatif, créé par l'appareil",
  "orderType": "DINE_IN",
  "tableId": "uuid (obligatoire si DINE_IN)",
  "customerName": "facultatif",
  "note": "facultatif",
  "items": [
    { "productId": "uuid", "variantId": null, "quantity": 2, "supplementIds": [], "note": "" }
  ]
}
```

`orderType` : `DINE_IN` ou `TAKE_AWAY`. Le client n'envoie jamais de prix.

## Paiements et caisse

| Méthode | Chemin | Permission | Corps |
|---|---|---|---|
| POST | `/api/orders/{id}/payments` | `PAYMENT_PROCESS` | `{amount, method, idempotencyKey}` |
| GET | `/api/orders/{id}/payments` | connecté | |
| GET | `/api/orders/{id}/receipt` | connecté | Ticket en texte brut |
| GET | `/api/cash/current`, `/sessions` | `CASH_MANAGE` | |
| POST | `/api/cash/open`, `/close` | `CASH_MANAGE` | `{amount}` (fond, puis espèces comptées) |

`method` : `CASH`, `CARD`, `MOBILE`, `OTHER`.

## Stock — lecture : `STOCK_MANAGE` ou `REPORT_VIEW` ; écriture : `STOCK_MANAGE`

| Méthode | Chemin | Corps |
|---|---|---|
| GET, POST | `/api/inventory/ingredients` | `{name, unit, minimumQuantity}` |
| PUT | `/api/inventory/ingredients/{id}` | |
| POST | `/api/inventory/ingredients/{id}/movements` | `{type: IN\|OUT\|ADJUSTMENT, quantity, reason}` ; `ADJUSTMENT` = quantité comptée |
| GET | `/api/inventory/movements?ingredientId=` | 200 derniers |
| GET, PUT | `/api/inventory/recipes/{productId}` | `{variantId?, items:[{ingredientId, quantity}]}` ; liste vide = supprimer |

## Fournisseurs et achats — `SUPPLIER_MANAGE`

| Méthode | Chemin | Corps |
|---|---|---|
| GET, POST | `/api/suppliers` | `{name, phone, email, address, active}` |
| PUT | `/api/suppliers/{id}` | |
| GET, POST | `/api/purchases` | `{supplierId, items:[{ingredientId, quantity, unitPrice}]}` |
| GET | `/api/purchases/{id}/items` | |
| POST | `/api/purchases/{id}/receive`, `/cancel` | |
| PUT | `/api/purchases/{id}/invoice` | `{invoiceNumber, paid}` |

## Dépenses — `EXPENSE_MANAGE`

| Méthode | Chemin | Corps |
|---|---|---|
| GET | `/api/expenses?from=&to=` | Mois en cours par défaut |
| POST | `/api/expenses` | `{category, description, amount, date?, paidFromCash}` |

## Rapports — `REPORT_VIEW`

| Méthode | Chemin |
|---|---|
| GET | `/api/reports/dashboard` |
| GET | `/api/reports/summary?from=&to=` |
| GET | `/api/reports/daily?from=&to=` |
| GET | `/api/reports/export.pdf?from=&to=` et `export.xlsx` |

## Notifications

| Méthode | Chemin |
|---|---|
| GET | `/api/notifications` |
| POST | `/api/notifications/{id}/read` |

WebSocket STOMP sur `/ws` (en-tête `Authorization` dans la trame `CONNECT`) : `/topic/orders` et
`/topic/notifications.<PERMISSION>`. Les clients ne peuvent pas envoyer de messages.

## Synchronisation hors ligne

`POST /api/sync`

```json
{
  "deviceId": "uuid",
  "deviceName": "Mobile",
  "operations": [
    { "operationId": "uuid", "type": "CREATE_ORDER", "orderId": "uuid", "payload": {} }
  ]
}
```

`type` : `CREATE_ORDER`, `ADD_ITEMS`, `CHANGE_STATUS`, `PAY` (500 opérations maximum). Le `payload` reprend le
corps de la route correspondante. Réponse, une ligne par opération : `APPLIED`, `DUPLICATE` ou `REJECTED` (avec
`error`). Les permissions sont vérifiées pour chaque opération.
