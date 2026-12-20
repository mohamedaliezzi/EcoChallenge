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
| `PARTICIPANT` | Utilisateur standard (inscription, participation, favoris, équipes, notifications) |
| `MODERATOR` | Modération des participations + accès admin |
| `ADMIN` | Administration complète (catégories, défis, dashboard, audit) |

Règles globales (SecurityConfig) :
- Public : `/api/auth/**`
- Public en GET : `/api/challenges/**`, `/api/categories/**`, `/api/leaderboard/**`, `/api/teams/**`, `/api/rewards`, `/uploads/**`
- `ADMIN` ou `MODERATOR` : `/api/admin/**`
- Toute autre route : authentifiée.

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
- **Rôle** : authentifié
- **Réponse 200** : tableau de `UserResponse`.

### GET `/api/users/{id}`
- **Rôle** : authentifié
- **Réponse 200** : `UserResponse`.
- **Erreurs** : `404` utilisateur introuvable.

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
- **Rôle** : `ADMIN` ou `MODERATOR`
- **Body** :

```json
{ "name": "Biodiversité", "description": "Protéger la nature", "icon": "leaf" }
```

- **Réponse 200** : catégorie créée.
- **Erreurs** : `400` validation.

### PUT `/api/admin/categories/{id}`
- **Rôle** : `ADMIN` ou `MODERATOR`
- **Body** : identique à POST.
- **Réponse 200** : catégorie mise à jour.
- **Erreurs** : `404` si absente.

### DELETE `/api/admin/categories/{id}`
- **Rôle** : `ADMIN` ou `MODERATOR`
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
- **Rôle** : `ADMIN` ou `MODERATOR`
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
- **Rôle** : `ADMIN` ou `MODERATOR`
- **Body** : identique à POST.
- **Réponse 200** : défi mis à jour.
- **Erreurs** : `404`.

### DELETE `/api/admin/challenges/{id}`
- **Rôle** : `ADMIN` ou `MODERATOR`
- **Réponse 200** : `{ "message": "Deleted" }`
- **Erreurs** : `404`.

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
  - un même utilisateur ne peut participer qu'une seule fois à un même défi (contrainte unique).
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
    { "id": 1, "fileName": "preuve.jpg", "fileType": "image/jpeg", "fileSize": 12345, "url": "/uploads/<stored>" }
  ]
}
```

- **Erreurs** : `400` (défi non actif / déjà participé), `404` défi introuvable.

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
- **Réponse 200** : récompenses réclamées par l'utilisateur (jointure `user_rewards` + `rewards`).
- **Note** : le flux de "claim/redeem" n'est pas exposé comme endpoint dédié dans le contrôleur actuel ; la table `user_rewards` existe pour le suivi.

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
- **Réponse 200** : liste des 200 derniers logs d'audit (acteur, action, entité, détails, timestamp).

---

## Notes d'intégration

- **Upload preuves** : utiliser `multipart/form-data` ; nom du champ fichier = `files` (répéter le champ pour plusieurs fichiers) ; champ texte = `description`.
- **CORS** : origines autorisées configurables (`app.cors.allowed-origins`), par défaut `http://localhost:5500`, `http://127.0.0.1:5500`, `http://localhost:3000`, `http://localhost:8081`.
- **Fichiers statiques** : les preuves sont exposées sous `/uploads/**` (lecture publique).
- **Pagination** : non implémentée sur les endpoints de liste (à prévoir si volume).
- **Idempotence approbation** : la référence `PARTICIPATION:{id}:APPROVE` est unique en base ; une double approbation ne crée pas de double transaction et renvoie une erreur métier.