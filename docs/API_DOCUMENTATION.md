# Documentation API — EcoChallenge 2.0

## Base

- **Base URL** : `http://localhost:8080`
- **Format** : JSON (`application/json`) sauf soumission de participation (multipart).
- **Authentification** : JWT Bearer token.
  - Header : `Authorization: Bearer <token>`
  - Token obtenu via `POST /api/auth/login` ou `POST /api/auth/register`.
- **Dates** : ISO-8601 (ex. `2026-04-01T10:00:00Z`, dates `YYYY-MM-DD`).
- **Erreurs** (format `GlobalExceptionHandler`) :

```json
{
  "timestamp": "2026-04-12T10:00:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "You already participated in this challenge",
  "path": "/api/challenges/1/participations"
}
```

Erreurs de validation (`@Valid`) :

```json
{
  "timestamp": "...",
  "status": 400,
  "error": "Validation Failed",
  "messages": { "email": "must be a well-formed email address" },
  "path": "/api/auth/register"
}
```

## Rôles et accès

| Rôle | Description |
|---|---|
| `PARTICIPANT` | Utilisateur standard (profil, participation, favoris, équipes, notifications) |
| `MODERATOR` | Modération des participations + consultation dashboard/audit uniquement |
| `ADMIN` | Administration complète (catégories, défis, utilisateurs, dashboard, audit) |

Règles globales (SecurityConfig) :
- Public : `/api/auth/**`
- Public en GET : `/api/challenges/**`, `/api/categories/**`, `/api/leaderboard/**`, `/api/teams/**`, `/api/rewards`
- `ADMIN` ou `MODERATOR` : `/api/admin/dashboard`, `/api/admin/audit-logs`, `/api/admin/analytics`, `/api/admin/participations/**`
- `ADMIN` uniquement : `/api/admin/categories/**`, `/api/admin/challenges/**`, `/api/admin/users/**`, `/api/admin/impact/**`, `/api/rewards/admin/**`, `/api/users` (liste)
- `PARTICIPANT` : profil `/api/users/me`, points, récompenses, favoris, équipes, notifications, gamification (`/api/me/**`, `/api/badges`).
- Toute autre route : authentifiée.
- **JWT requis** : `JWT_SECRET` (≥ 32 caractères) doit être fourni via l'environnement ; le backend refuse de démarrer sinon.
- Les tokens des comptes désactivés ou supprimés sont ignorés (`401`).

> **Changement de contrat** : `/uploads/**` n'est plus exposé publiquement. Les preuves se téléchargent via l'endpoint sécurisé `GET /api/participations/{participationId}/media/{mediaId}` (propriétaire ou modérateur/admin).

---

## 1. Auth

### POST `/api/auth/register`
- **Rôle** : public
- **Body** :

```json
{
  "fullName": "Nouveau User",
  "email": "nouveau@example.com",
  "password": "Password123!",
  "city": "Tunis"
}
```

- **Réponse 200** :

```json
{
  "token": "<jwt>",
  "type": "Bearer",
  "user": {
    "id": 10,
    "fullName": "Nouveau User",
    "email": "nouveau@example.com",
    "bio": null,
    "avatarUrl": null,
    "city": "Tunis",
    "totalPoints": 0,
    "enabled": true,
    "roles": ["PARTICIPANT"],
    "createdAt": "2026-04-12T10:00:00"
  }
}
```

- **Erreurs** : `400` validation / email déjà utilisé.

### POST `/api/auth/login`
- **Rôle** : public
- **Body** :

```json
{ "email": "ali@ecochallenge.local", "password": "Password123!" }
```

- **Réponse 200** : même forme que register (`token`, `type`, `user`).
- **Erreurs** : `400` validation, `401` identifiants invalides.

### GET `/api/auth/me`
- **Rôle** : authentifié
- **Réponse 200** : `UserResponse` (voir schéma utilisateur).

---

## 2. Utilisateurs

### GET `/api/users/me`
- **Rôle** : authentifié
- **Réponse 200** : profil courant.

### PUT `/api/users/me`
- **Rôle** : authentifié
- **Body** :

```json
{ "fullName": "Ali Ben Salah", "bio": "Eco-friendly", "avatarUrl": "https://...", "city": "Tunis" }
```

- **Réponse 200** : `UserResponse` mis à jour.
- **Erreurs** : `400` validation.

### GET `/api/users`
- **Rôle** : `ADMIN` uniquement
- **Réponse 200** : tableau de `UserResponse`.
- **Erreurs** : `403` si rôle insuffisant.

### GET `/api/users/{id}`
- **Rôle** : `ADMIN` ou propriétaire du profil
- **Réponse 200** : `UserResponse`.
- **Erreurs** : `403` si pas propriétaire ni admin, `404` utilisateur introuvable.

#### Schéma `UserResponse`
```json
{
  "id": 3,
  "fullName": "Ali Participant",
  "email": "ali@ecochallenge.local",
  "bio": "Etudiant engage pour la planete",
  "avatarUrl": null,
  "city": "Tunis",
  "totalPoints": 130,
  "enabled": true,
  "roles": ["PARTICIPANT"],
  "createdAt": "..."
}
```

---

## 3. Catégories

### GET `/api/categories`
- **Rôle** : public
- **Réponse 200** : tableau de catégories.

```json
[{ "id": 1, "name": "Recyclage", "description": "Trier et recycler les dechets", "icon": "recycle", "createdAt": "..." }]
```

### POST `/api/admin/categories`
- **Rôle** : `ADMIN` uniquement
- **Body** :

```json
{ "name": "Biodiversité", "description": "Protéger la nature", "icon": "leaf" }
```

- **Réponse 200** : catégorie créée.
- **Erreurs** : `400` validation.

### PUT `/api/admin/categories/{id}`
- **Rôle** : `ADMIN` uniquement
- **Body** : identique à POST.
- **Réponse 200** : catégorie mise à jour.
- **Erreurs** : `404` si absente.

### DELETE `/api/admin/categories/{id}`
- **Rôle** : `ADMIN` uniquement
- **Réponse 200** : `{ "message": "Deleted" }`
- **Erreurs** : `404` absente, `400` si catégorie utilisée (`Category is in use and cannot be deleted`).

---

## 4. Défis

### GET `/api/challenges`
- **Rôle** : public
- **Query params** (optionnels) :
  - `status` : ex. `ACTIVE`, `DRAFT`, `INACTIVE`, `ARCHIVED`
  - `categoryId` : entier
  - `difficulty` : `EASY` | `MEDIUM` | `HARD`
  - `q` : recherche texte (titre/description selon implémentation repository)
- **Réponse 200** : tableau de défis.

```json
{
  "id": 1,
  "categoryId": 1,
  "createdBy": 1,
  "title": "Tri selectif a la maison",
  "description": "...",
  "instructions": "...",
  "imageUrl": null,
  "points": 50,
  "difficulty": "EASY",
  "startDate": "2026-01-01",
  "endDate": "2026-12-31",
  "status": "ACTIVE",
  "createdAt": "...",
  "updatedAt": "..."
}
```

### GET `/api/challenges/{id}`
- **Rôle** : public
- **Réponse 200** : défi.
- **Erreurs** : `404`.

### POST `/api/admin/challenges`
- **Rôle** : `ADMIN` uniquement
- **Body** :

```json
{
  "categoryId": 1,
  "title": "Nouveau défi",
  "description": "Description",
  "instructions": "Étapes / preuve attendue",
  "imageUrl": null,
  "points": 40,
  "difficulty": "EASY",
  "startDate": "2026-01-01",
  "endDate": "2026-12-31",
  "status": "ACTIVE"
}
```

- **Réponse 200** : défi créé (avec `createdBy` = utilisateur courant).
- **Erreurs** : `400` validation.

### PUT `/api/admin/challenges/{id}`
- **Rôle** : `ADMIN` uniquement
- **Body** : identique à POST.
- **Réponse 200** : défi mis à jour.
- **Erreurs** : `404`.

### DELETE `/api/admin/challenges/{id}`
- **Rôle** : `ADMIN` uniquement
- **Comportement** : suppression si aucune participation ; sinon **archivage** (`status=ARCHIVED`) pour préserver l'historique et les transactions de points.
- **Réponse 200** : `{ "message": "Deleted or archived" }`
- **Erreurs** : `404`.
- **Audit** : `DELETE_CHALLENGE` ou `ARCHIVE_CHALLENGE`.

---

## 5. Participations

### POST `/api/challenges/{id}/participations`
- **Rôle** : authentifié
- **Content-Type** : `multipart/form-data`
- **Champs multipart** :
  - `description` *(texte, optionnel)* : description de la preuve.
  - `files` *(fichier, optionnel, répétable)* : une ou plusieurs preuves (images/fichiers). **Le nom du champ est `files`**.
- **Contraintes métier** :
  - le défi doit exister et être `ACTIVE` ;
  - la date courante doit être dans `[start_date, end_date]` ;
  - un même utilisateur ne peut participer qu'une seule fois à un même défi (contrainte unique) ; une participation `REJECTED` peut être supprimée puis soumise à nouveau ;
  - les fichiers sont validés par **signature binaire (magic bytes)** : extensions seule refusée ; types autorisés : JPEG, PNG, GIF, WEBP, PDF ; taille max 5 Mo.
- **Réponse 200** : détail de participation enrichi.

```json
{
  "id": 9,
  "challengeId": 5,
  "userId": 3,
  "description": "Preuve",
  "status": "PENDING",
  "pointsAwarded": 0,
  "submittedAt": "...",
  "reviewedAt": null,
  "reviewedBy": null,
  "challengeTitle": "Douche de 5 minutes",
  "challengePoints": 40,
  "userFullName": "Ali Participant",
  "userEmail": "ali@ecochallenge.local",
  "media": [
    { "id": 1, "fileName": "preuve.jpg", "fileType": "image/jpeg", "fileSize": 12345, "url": "/api/participations/9/media/1" }
  ]
}
```

- **Erreurs** : `400` (défi non actif / hors période / déjà participé / type de fichier invalide), `403`, `404` défi introuvable.

### GET `/api/participations/{participationId}/media/{mediaId}`
- **Rôle** : propriétaire de la participation, `MODERATOR` ou `ADMIN`
- **Réponse 200** : contenu du fichier avec `Content-Type` détecté, `Content-Disposition: attachment`, `X-Content-Type-Options: nosniff`.
- **Erreurs** : `403` si pas autorisé, `404` si participation ou média introuvable, `404` si fichier absent sur le disque.
- **Note** : remplace l'ancien accès public `/uploads/**` (désormais indisponible).

### GET `/api/participations/me`
- **Rôle** : authentifié
- **Réponse 200** : liste des participations de l'utilisateur courant (enrichies).

### GET `/api/participations/{id}`
- **Rôle** : authentifié (propriétaire) ou `ADMIN`/`MODERATOR`
- **Réponse 200** : détail enrichi.
- **Erreurs** : `403` si pas propriétaire ni admin/modérateur, `404` si absente.

### GET `/api/admin/participations/pending`
- **Rôle** : `ADMIN` ou `MODERATOR`
- **Réponse 200** : participations en attente.

### GET `/api/admin/participations`
- **Rôle** : `ADMIN` ou `MODERATOR`
- **Réponse 200** : toutes les participations.

### POST `/api/admin/participations/{id}/approve`
- **Rôle** : `ADMIN` ou `MODERATOR`
- **Body** (optionnel) :

```json
{ "comment": "Preuve valide" }
```

- **Effets** :
  - passe la participation `PENDING` -> `APPROVED` (mise à jour conditionnelle) ;
  - crée une transaction de points `EARN` avec référence unique `PARTICIPATION:{id}:APPROVE` (idempotent) ;
  - incrémente `users.total_points` uniquement si la transaction a été insérée ;
  - crée une notification `PARTICIPATION_APPROVED` ;
  - ajoute un audit log + une ligne de review.
- **Réponse 200** : détail participation après approbation.
- **Erreurs** : `400` si participation non en attente (y compris répétition d'approbation), `404` si absente.

### POST `/api/admin/participations/{id}/reject`
- **Rôle** : `ADMIN` ou `MODERATOR`
- **Body** (optionnel) : `{ "comment": "Motif" }`
- **Effets** : statut `REJECTED`, notification `PARTICIPATION_REJECTED` (avec motif si fourni), audit log, review.
- **Réponse 200** : détail participation.
- **Erreurs** : `400` si non en attente, `404`.

---

## 6. Récompenses

### GET `/api/rewards`
- **Rôle** : public
- **Réponse 200** : récompenses actives.

```json
[{ "id": 1, "name": "Gourde reutilisable", "description": "...", "points_cost": 100, "stock": 50, "active": true, "created_at": "..." }]
```

### GET `/api/rewards/me`
- **Rôle** : authentifié
- **Réponse 200** : récompenses réclamées par l'utilisateur (jointure `reward_redemptions` + `rewards`, vue de compatibilité `user_rewards`).
- **Note** : le flux d'échange est exposé par `POST /api/rewards/{id}/redeem` (section 12).

---

## 7. Classement

### GET `/api/leaderboard`
- **Rôle** : public
- **Query params** : `period=all|week|month` (défaut `all`)
- **Réponse 200** :

```json
[
  { "user_id": 3, "full_name": "Ali Participant", "city": "Tunis", "points": 190 }
]
```

- `all` : somme des transactions `EARN` (classement global par points gagnés).
- `week` / `month` : fenêtre glissante 7/30 jours sur `point_transactions.created_at`.

### GET `/api/leaderboard/teams`
- **Rôle** : public
- **Réponse 200** :

```json
[{ "team_id": 1, "name": "Green Titans", "points": 190, "members": 2 }]
```

---

## 8. Équipes

### GET `/api/teams`
- **Rôle** : public
- **Réponse 200** : liste des équipes avec owner, nombre de membres, points agrégés.

### GET `/api/teams/{id}`
- **Rôle** : public
- **Réponse 200** :

```json
{
  "id": 1,
  "name": "Green Titans",
  "description": "...",
  "owner_id": 3,
  "owner_name": "Ali Participant",
  "members": [
    { "id": 3, "full_name": "Ali Participant", "city": "Tunis", "total_points": 190, "role": "OWNER" }
  ]
}
```

- **Erreurs** : `404`.

### POST `/api/teams`
- **Rôle** : authentifié
- **Body** :

```json
{ "name": "Green Squad", "description": "Equipe campus" }
```

- **Effets** : crée l'équipe, ajoute le créateur comme `OWNER`, écrit un audit log.
- **Réponse 200** : détail de l'équipe créée.
- **Erreurs** : `400` validation / nom dupliqué (contrainte DB).

### POST `/api/teams/{id}/join`
- **Rôle** : authentifié
- **Règle** : un utilisateur ne peut appartenir qu'à une seule équipe (doit quitter avant).
- **Réponse 200** : `{ "message": "Joined team" }`
- **Erreurs** : `400` déjà membre d'une équipe, `404` équipe introuvable.

### POST `/api/teams/{id}/leave`
- **Rôle** : authentifié
- **Règles** :
  - membre : quitte l'équipe ;
  - owner avec autres membres : refusé (`Owner cannot leave a team that still has members`) ;
  - owner seul : suppression de l'équipe.
- **Réponse 200** : `{ "message": "Left team" }` ou `{ "message": "Team deleted" }`.
- **Erreurs** : `400` non membre, `404`.

---

## 9. Favoris

### GET `/api/favorites`
- **Rôle** : authentifié
- **Réponse 200** : liste de défis favoris (objets challenge).

### POST `/api/favorites/{challengeId}`
- **Rôle** : authentifié
- **Réponse 200** : `{ "message": "Added to favorites" }`
- **Erreurs** : `404` défi introuvable.

### DELETE `/api/favorites/{challengeId}`
- **Rôle** : authentifié
- **Réponse 200** : `{ "message": "Removed from favorites" }`

---

## 10. Notifications

### GET `/api/notifications`
- **Rôle** : authentifié
- **Réponse 200** : notifications de l'utilisateur (les plus récentes).

### PATCH `/api/notifications/{id}/read`
- **Rôle** : authentifié
- **Réponse 200** : `{ "message": "ok" }`
- **Erreurs** : `404` si notification absente / n'appartient pas à l'utilisateur.

---

## 11. Admin

### GET `/api/admin/dashboard`
- **Rôle** : `ADMIN` ou `MODERATOR`
- **Réponse 200** :

```json
{
  "users": 5,
  "challenges": 5,
  "participations": 6,
  "pendingParticipations": 1,
  "approvedParticipations": 4,
  "rejectedParticipations": 1,
  "pointsDistributed": 240,
  "byCategory": [{ "category": "Recyclage", "participations": 2 }],
  "recentParticipations": [
    { "id": 6, "status": "REJECTED", "submitted_at": "...", "user_name": "Youssef Participant", "challenge_title": "Douche de 5 minutes" }
  ]
}
```

### GET `/api/admin/audit-logs`
- **Rôle** : `ADMIN` ou `MODERATOR`
- **Paramètre** : `limit` (1..500, défaut 200).
- **Réponse 200** : liste des derniers logs d'audit (acteur, action, entité, détails, timestamp).

### GET `/api/admin/analytics`
- **Rôle** : `ADMIN` ou `MODERATOR`
- **Paramètre** : `period = all | week | month` (défaut `all`).
- **Réponse 200** : `{ period, submissions, approvalRate, pointsEarned, activeUsers, byStatus }`.

---

## 12. Points, récompenses et profil (LOT 3)

### GET `/api/me/points`
- **Rôle** : authentifié. Réponse : `{ "userId": 3, "totalPoints": 130 }`.

### GET `/api/me/points/history`
- **Rôle** : authentifié. Réponse : liste des transactions (`EARN`, `SPEND`, `ADJUST`) de l'utilisateur.

### POST `/api/users/me/change-password`
- **Rôle** : authentifié.
- **Body** : `{ "oldPassword": "...", "newPassword": "..." }` (`newPassword` ≥ 8 caractères).
- **Réponse** : `200 { "message": "Password changed" }` ; `400` si ancien mot de passe incorrect ou nouveau identique.

### POST `/api/rewards/{id}/redeem`
- **Rôle** : authentifié.
- **Effet transactionnel** : vérification solde, décrément atomique du stock, transaction `SPEND` à référence unique, notification.
- **Réponse 200** : `{ "redemptionId", "rewardId", "pointsSpent", "remainingPoints" }`.
- **Erreurs** : `400` solde insuffisant / rupture de stock, `404` récompense inconnue.

### Récompenses — administration (`ADMIN`)
- `GET /api/rewards/admin/all` : catalogue complet (actif ou non).
- `POST /api/rewards/admin` : création (`RewardRequest`).
- `PUT /api/rewards/admin/{id}` : mise à jour (`RewardRequest`).
- `DELETE /api/rewards/admin/{id}` : suppression.

`RewardRequest` : `{ "name", "description", "pointsCost", "stock", "imageUrl", "active" }`.

### Administration des utilisateurs (`ADMIN`)
- `GET /api/admin/users?q=&enabled=&role=` : liste filtrée (sans hash de mot de passe).
- `PATCH /api/admin/users/{id}/status` : `{ "enabled": true|false }` (auto-désactivation refusée).
- `PUT /api/admin/users/{id}/role` : `{ "role": "PARTICIPANT|MODERATOR|ADMIN" }`.
- `POST /api/admin/users/{id}/points/adjust` : `{ "amount": >0, "reason": "..." }` (transaction `ADJUST` audité).

---

## 13. Gamification et impact (LOT 3)

| Endpoint | Rôle | Réponse |
|---|---|---|
| `GET /api/me/progression` | authentifié | `{ xp_total, level, title, next_xp, next_title }` |
| `GET /api/me/xp` | authentifié | historique des transactions XP |
| `GET /api/badges` | authentifié | catalogue des badges actifs |
| `GET /api/me/badges` | authentifié | badges obtenus |
| `GET /api/me/streak` | authentifié | `{ current_streak, longest_streak, last_activity_date }` |
| `GET /api/me/stats` | authentifié | participations par statut, points, XP, badges, catégories favorites |
| `GET /api/me/impact` | authentifié | synthèse des impacts calculés par facteur |
| `GET /api/me/impact/history` | authentifié | détail des calculs d'impact |
| `GET /api/challenges/{id}/impact` | public | configuration d'impact du défi |

Administration (`ADMIN`) :
- `GET /api/admin/impact/factors` : facteurs et sources.
- `PUT /api/admin/impact/factors/{code}` : `{ "value": 0.15, "source": "..." }` (met `source` et incrémente `version`).
- `PUT /api/admin/impact/challenges/{id}` : `{ "factorCode": "BIKE_KM", "quantity": 10 }`.

> **Règle d'intégrité** : aucun impact n'est calculé tant que `factor_value` est `NULL` ou que `source = NOT_DOCUMENTED`. Aucun chiffre écologique n'est inventé par le backend.

> Points dépensables et XP de progression sont **séparés** : l'approbation crédite des points (source `point_transactions`) et de l'XP (source `user_xp_transactions` avec référence unique), puis évalue badges, séries, missions et impact reproductible.

---

## 14. Notifications complémentaires

- `GET /api/notifications?unreadOnly=true|false` (défaut `false`).
- `GET /api/notifications/unread-count` → `{ "count": n }`.
- `POST /api/notifications` (`ADMIN`) : `{ "userId", "type", "title", "message", "link" }`.

---

## Notes d'intégration

- **Upload preuves** : utiliser `multipart/form-data` ; nom du champ fichier = `files` (répéter le champ pour plusieurs fichiers) ; champ texte = `description`. Le type est vérifié par magic bytes, pas par l'extension.
- **CORS** : origines autorisées configurables (`app.cors.allowed-origins`), par défaut `http://localhost:5500`, `http://127.0.0.1:5500`, `http://localhost:3000`, `http://localhost:8081`.
- **Médias** : plus d'accès statique public. Télécharger via `GET /api/participations/{participationId}/media/{mediaId}` avec le JWT. Prévoir la mise à jour des clients Android/Web qui utilisaient `/uploads/**`.
- **Migrations** : Flyway est disponible mais désactivé par défaut (`FLYWAY_ENABLED=false`). Voir `backend/src/main/resources/db/migration/` et la section installation avant activation.
- **Pagination** : contrat complet sur `/api/v1/**` (section 20) ; les routes `/api/**` historiques restent en tableaux avec pagination opt-in (`page`/`size`/`sort`). Limites serveur conservées : audit `limit ≤ 500`, listes admin et historiques `LIMIT 500`.
- **Idempotence approbation** : la référence `PARTICIPATION:{id}:APPROVE` est unique en base ; une double approbation ne crée pas de double transaction et renvoie une erreur métier.
- **Format d'erreur uniforme** : `timestamp`, `status`, `error`, `message`, `path` (401/403 inclus).
- **Contrat Android** : conserver `Authorization: Bearer <token>` sur toutes les routes protégées ; en cas de `401`, supprimer le token stocké et renvoyer vers login ; en cas de `403`, afficher un message d'accès refusé ; en cas de `404` sur un média, ne pas retenter avec `/uploads/**`.
- **Contrat Web admin** : intercepter globalement `401/403` et afficher la propriété `message` de la réponse JSON ; le catalogue de récompenses admin utilise désormais `/api/rewards/admin/all` (le catalogue public reste `/api/rewards`).
- **Migration clients** : remplacer toute URL `https://<host>/uploads/<fichier>` par `/api/participations/{participationId}/media/{mediaId}` avec JWT. Le champ `media[].url` renvoyé par les endpoints de participation fournit déjà cette URL.

---

## 15. Versionnement `/api/v1/**` et compatibilité (LOT F)

Toutes les routes cibles du cahier (§9.1) reposent sur des contrôleurs réels ; aucun endpoint fictif n'a été ajouté. Les routes `/api/**` historiques sont conservées sans rupture.

| Domaine cahier `/api/v1/**` | Équivalent legacy conservé | Accès |
|---|---|---|
| `/api/v1/auth/**`, `/api/v1/auth/me` | `/api/auth/**` | public / `me` authentifié |
| `/api/v1/users/**`, `/api/v1/admin/users/**` | `/api/users/**`, `/api/admin/users/**` | authentifié / ADMIN |
| `/api/v1/categories`, `/api/v1/admin/categories/**` | `/api/categories`, `/api/admin/categories/**` | public GET / ADMIN |
| `/api/v1/challenges/**`, `/api/v1/admin/challenges/**` | `/api/challenges/**`, `/api/admin/challenges/**` | public GET / ADMIN |
| `/api/v1/participations/**`, `/api/v1/admin/participations/**`, `/api/v1/admin/moderation/**` | `/api/participations/**`, `/api/admin/participations/**` | authentifié / MODERATOR+ |
| `/api/v1/teams/**`, `/api/v1/favorites/**` | `/api/teams/**`, `/api/favorites/**` | public GET / authentifié |
| `/api/v1/leaderboard`, `/api/v1/leaderboard/teams` | `/api/leaderboard`, `/api/leaderboard/teams` | public |
| `/api/v1/rewards/**` | `/api/rewards/**` | public GET / authentifié / ADMIN |
| `/api/v1/notifications/**`, `/api/v1/notifications/preferences` | `/api/notifications/**` | authentifié (POST ADMIN) |
| `/api/v1/gamification/levels`, `/badges`, `/streaks` | `/api/me/progression`, `/api/badges`, `/api/me/streak` | authentifié |
| `/api/v1/missions`, `/api/v1/missions/{id}`, `/api/v1/me/missions` | `/api/missions`, `/api/me/missions` | public catalogue / authentifié |
| `/api/v1/seasons`, `/api/v1/seasons/{id}/ranking` | `/api/seasons`, `/api/seasons/{id}/ranking` | public |
| `/api/v1/impact/factors` | `/api/admin/impact/factors` | authentifié (`ADMIN` pour écriture) |
| `/api/v1/admin/analytics`, `/api/v1/admin/audit`, `/api/v1/admin/audit-logs` | `/api/admin/analytics`, `/api/admin/audit-logs` | MODERATOR+ |

> Cohérence de sécurité : `/api/badges` et `/api/admin/impact/factors` étant authentifiés en legacy, leurs alias `/api/v1/gamification/badges` et `/api/v1/impact/factors` le sont également. Seuls les catalogues publics restent `permitAll`.

## 16. Sécurité des jetons et du reset password (LOT C)

- `POST /api/auth/refresh` : `{ "refreshToken": "<opaque>" }` → nouveau JWT + nouveau refresh token (rotation). Réutilisation d'un refresh déjà utilisé → `401` et **révocation de toute la famille**.
- `POST /api/auth/logout` : révoque l'access token (`jti`) et la famille refresh courante ; incrémente `user_token_versions`.
- `POST /api/auth/forgot-password` : `{ "email": "..." }` → toujours `200` (anti-énumération), génère un token opaque à empreinte SHA-256 avec expiration MySQL.
- `POST /api/auth/reset-password` : `{ "token": "...", "newPassword": "..." }` → à usage unique, révoque la famille de jetons.
- Livraison email : `PASSWORD_RESET_DELIVERY=logging` (par défaut, aucun secret dans les logs) ou `in-memory` (tests/dev). Aucune livraison SMTP/push fictive.
- Rate limiting `RateLimitFilter` : `RATE_LIMIT_MAX_ATTEMPTS` (défaut 10) requêtes par `RATE_LIMIT_WINDOW_SECONDS` (défaut 60) sur login/refresh/reset → `429` JSON uniforme.
- **Horloge** : toutes les expirations sont comparées à `NOW()` / écrites via `FROM_UNIXTIME(?)` côté MySQL (jamais `LocalDateTime` Java), évitant les écarts de fuseau JVM/JDBC.

## 17. Gamification, missions et impact reproductible (LOT B, D)

- `GET /api/v1/missions`, `GET /api/v1/missions/{id}` : catalogue actif (fenêtre `start_date`/`end_date` incluse).
- `GET /api/v1/me/missions` : progression calculée **exclusivement côté serveur** depuis `participations`, `point_transactions`, `user_levels`, `user_streaks` ; plafonnée à `target_value`.
- `POST /api/v1/admin/missions`, `PATCH /api/v1/admin/missions/{id}?active=true|false` (`ADMIN`) : gestion des missions.
- Récompenses de mission : atomiques et idempotentes via références uniques `MISSION:{id}:XP`, `MISSION:{id}:POINTS`, `MISSION_BADGE:{id}:{badgeId}` ; `completed_at` passé de `NULL` à non-NULL une seule fois.
- `user_impact` stocke le snapshot complet (`factor_code`, `factor_label`, `factor_unit`, `factor_value`, `factor_version`, `factor_source`) : `impactHistory()` ne dépend plus de la version courante du facteur. Backfill non destructif via `V4`.
- Règles vérifiées : seuils niveaux 2→5 (100/300/600/1000 XP), rupture de streak, idempotence des badges.

## 18. Pagination et classements (LOT E)

- Sur `/api/v1/**`, les listes renvoient :
  ```json
  { "content": [...], "page": 0, "size": 20, "totalElements": 42, "totalPages": 3, "sort": "points,desc" }
  ```
- Paramètres : `page` ≥ 0 (défaut 0), `size` 1..100 (défaut 20), `sort=colonne,asc|desc` ; **colonnes en whitelist** : toute autre valeur renvoie `400 Invalid sort column`.
- `GET /api/v1/leaderboard?period=all|week|month` et `GET /api/v1/leaderboard/teams?period=all|week|month` calculent les points depuis `point_transactions` (`EARN`), avec filtres 7/30 jours et sans divulgation d'email.
- Les routes `/api/**` conservent leur forme historique (tableau) ; `page`/`size`/`sort` y activent la pagination de façon opt-in.

## 19. Extensions P2 justifiées (LOT I)

| Route | Rôle | Comportement |
|---|---|---|
| `GET /api/v1/seasons`, `GET /api/v1/seasons/{id}` | public | Catalogue paginé des saisons |
| `GET /api/v1/seasons/{id}/ranking` | public | Classement recalculé depuis `point_transactions` + `user_xp_transactions` sur la fenêtre de la saison, stocké dans `season_rankings` (aucune donnée fictive, aucun email exposé) |
| `POST /api/v1/admin/seasons` | ADMIN | Création (`code`, `name`, `description`, `startDate`, `endDate`) |
| `GET/PUT /api/v1/notifications/preferences` | authentifié | Préférences in-app/email + consentement push (`push_consent_at`) ; `push_delivery_enabled: false` : **aucune livraison push simulée** (§14.2) |
| `POST /api/v1/teams/{teamId}/invitations?inviteeId=` | propriétaire de l'équipe | Crée une invitation `PENDING` (unique par équipe/invité) |
| `GET /api/v1/teams/invitations/mine` | authentifié | Invitations reçues |
| `POST /api/v1/teams/invitations/{id}/respond` | invité | `{ "accept": true|false }` ; accepter ajoute `team_members` sous contrainte d'appartenance unique |
| `GET /api/v1/challenges/{id}/media` | public | Galerie paginée du défi (`challenge_media`) |
| `POST /api/v1/admin/challenges/{id}/media` | ADMIN | Multipart `file` + `caption` ; mêmes contrôles magic bytes / 5 Mo / nom aléatoire que les preuves |

**Arbitrage récompenses** : `reward_redemptions` (cahier §8.1 P1) est la table physique canonique ; `user_rewards` est une **vue de compatibilité** (`CREATE OR REPLACE VIEW`) exposant exactement les mêmes colonnes. Une seule ligne par échange, sans doublon ni double débit.

## 20. Concurrence & validation fichiers (LOT G)

- Concurrence vérifiée sur MySQL isolé : double approbation (1 seul `APPROVED`, 1 seul `PARTICIPATION:{id}:APPROVE`, 1 seul `XP:{id}:APPROVE`), double échange sur `stock=1` (1 seul `SPEND`, stock jamais négatif), double attribution XP de même référence (1 seule ligne).
- Fichiers : limite exacte 5 Mo acceptée / +1 octet refusée ; JPEG/PNG/GIF/WEBP/PDF détectés par **magic bytes** ; faux fichiers et MIME spoofé refusés ; nom stocké UUID + extension issue du type détecté ; traversal neutralisé à l'upload et au téléchargement ; accès tiers et compte désactivé → 401/403 ; `Content-Type` détecté + `X-Content-Type-Options: nosniff` + `Content-Disposition: attachment`.

## 21. Site public et espace d'administration web

### Données publiques

| Endpoint | Réponse |
|---|---|
| `GET /api/v1/public/stats` | `members`, `openChallenges`, `validatedActions`, `teams`, `since`, `until`, `byCategory[{name, icon, actions}]`, `impact[{code, label, unit, factor_value, factor_version, source, calculations, total_quantity, total_value, since, until}]` |
| `GET /api/v1/public/teams` | `[{name, description, members, actions}]` : totaux par équipe, sans nom de membre |
| `GET /api/v1/public/progression` | `levels[{level, xp_required, title}]`, `badges[{code, name, description, icon, criteria_type, criteria_value}]` |
| `POST /api/v1/public/contact` | Corps `{name, email, subject, message}` (message de 10 à 2000 caractères), réponse `201`. Limité en fréquence (`429`). Le champ `website` est un piège à robots : il doit rester vide. |

### Administration

| Endpoint | Rôle | Description |
|---|---|---|
| `GET /api/v1/admin/moderation/search?status=&q=&userId=&page=&size=` | MODERATOR+ | Participations enrichies : preuves, décision, commentaire et modérateur |
| `GET /api/v1/admin/analytics?period=all\|week\|month` | MODERATOR+ | Ajoute `newUsers`, `byCategory`, `topChallenges`, `impact` et `timeline{unit, today, submitted, approved}`. Les jours sans activité ne sont pas renvoyés. |
| `GET /api/v1/admin/audit?q=&entity=&page=&size=&sort=` | MODERATOR+ | Recherche dans le journal, filtre par entité |
| `POST /api/v1/admin/notifications/broadcast` | ADMIN | `{audience: ALL\|PARTICIPANT\|MODERATOR\|TEAM\|USER, targetId, title, message}` → `{recipients}`. Respecte la préférence de notification de chacun. |
| `GET /api/v1/admin/contact-messages?handled=&page=&size=` | ADMIN | Messages du formulaire de contact |
| `PATCH /api/v1/admin/contact-messages/{id}?handled=true\|false` | ADMIN | Marque un message comme traité ou le rouvre |
| `GET /api/v1/admin/teams/{id}/invitations` | ADMIN | Invitations d'une équipe |
| `GET /api/v1/admin/users/{id}/points` | ADMIN | Historique des points d'un compte |
| `GET /api/v1/rewards/admin/redemptions` | ADMIN | Récompenses attribuées |

### Comportements modifiés

- Un défi en brouillon (`DRAFT`) n'est visible que des administrateurs, dans la liste comme par son identifiant (`404`).
- `CategoryRequest` accepte `sortOrder` ; les catégories sont renvoyées dans cet ordre.
- `RewardRequest` accepte `availableFrom`, `availableUntil` et `conditions`. Une récompense hors période ne peut pas être échangée. Une récompense déjà échangée ne peut plus être supprimée (`400`) : il faut la désactiver.
- Les changements de catégories, récompenses, missions, saisons, facteurs et impacts de défi sont inscrits au journal d'audit avec leur auteur.
