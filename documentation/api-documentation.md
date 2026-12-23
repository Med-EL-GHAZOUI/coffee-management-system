# API

Base : `http://<serveur>:8080`. En-tête `Authorization: Bearer <accessToken>`, sauf connexion et santé.

| Méthode | Chemin |
|---|---|
| GET | `/api/audit` |
| GET | `/api/audit/logins` |
| POST | `/api/auth/login` |
| POST | `/api/auth/logout` |
| GET | `/api/auth/me` |
| POST | `/api/auth/password` |
| POST | `/api/auth/refresh` |
| POST | `/api/cash/close` |
| GET | `/api/cash/current` |
| POST | `/api/cash/open` |
| GET | `/api/cash/sessions` |
| GET | `/api/categories` |
| POST | `/api/categories` |
| DELETE | `/api/categories/{id}` |
| PUT | `/api/categories/{id}` |
| GET | `/api/expenses` |
| POST | `/api/expenses` |
| GET | `/api/health` |
| GET | `/api/inventory/ingredients` |
| POST | `/api/inventory/ingredients` |
| PUT | `/api/inventory/ingredients/{id}` |
| POST | `/api/inventory/ingredients/{id}/movements` |
| GET | `/api/inventory/movements` |
| GET | `/api/inventory/recipes/{productId}` |
| PUT | `/api/inventory/recipes/{productId}` |
| GET | `/api/notifications` |
| POST | `/api/notifications/{id}/read` |
| GET | `/api/orders` |
| POST | `/api/orders` |
| GET | `/api/orders/open` |
| GET | `/api/orders/{id}` |
| POST | `/api/orders/{id}/cancel` |
| POST | `/api/orders/{id}/discount` |
| POST | `/api/orders/{id}/items` |
| DELETE | `/api/orders/{id}/items/{itemId}` |
| POST | `/api/orders/{id}/merge` |
| GET | `/api/orders/{id}/payments` |
| POST | `/api/orders/{id}/payments` |
| GET | `/api/orders/{id}/receipt` |
| POST | `/api/orders/{id}/status` |
| POST | `/api/orders/{id}/transfer` |
| GET | `/api/products` |
| POST | `/api/products` |
| DELETE | `/api/products/{id}` |
| PUT | `/api/products/{id}` |
| GET | `/api/products/{id}/photo` |
| PUT | `/api/products/{id}/photo` |
| DELETE | `/api/products/{id}/photo` |
| GET | `/api/purchases` |
| POST | `/api/purchases` |
| POST | `/api/purchases/{id}/cancel` |
| PUT | `/api/purchases/{id}/invoice` |
| GET | `/api/purchases/{id}/items` |
| POST | `/api/purchases/{id}/receive` |
| GET | `/api/reports/daily` |
| GET | `/api/reports/dashboard` |
| GET | `/api/reports/export.{format:xlsx|pdf}` |
| GET | `/api/reports/summary` |
| GET | `/api/supplements` |
| POST | `/api/supplements` |
| PUT | `/api/supplements/{id}` |
| GET | `/api/suppliers` |
| POST | `/api/suppliers` |
| PUT | `/api/suppliers/{id}` |
| POST | `/api/sync` |
| GET | `/api/tables` |
| POST | `/api/tables` |
| DELETE | `/api/tables/{id}` |
| PUT | `/api/tables/{id}` |
| POST | `/api/tables/{id}/release` |
| POST | `/api/tables/{id}/reserve` |
| GET | `/api/users` |
| POST | `/api/users` |
| PUT | `/api/users/{id}` |

La photo s’envoie en corps brut (`application/octet-stream`), JPEG ou PNG, 5 Mo maximum ; `imageUrl`
du produit pointe alors sur `/api/products/{id}/photo?v=…`.

WebSocket STOMP sur `/ws` (jeton dans la trame CONNECT) : `/topic/orders`, `/topic/notifications.<PERMISSION>`.
