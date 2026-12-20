# Architecture — EcoChallenge 2.0

## Vue globale

EcoChallenge 2.0 suit une architecture client-serveur classique :

- **Clients** : application web admin (HTML/CSS/JS) et application Android (Kotlin/XML).
- **Backend** : API REST Spring Boot (stateless, JWT).
- **Persistance** : MySQL 8.4.
- **Stockage fichiers** : système de fichiers local (`uploads/`) exposé en lecture via `/uploads/**`.

```mermaid
flowchart LR
  subgraph Clients
    W[Web Admin\nHTML/CSS/JS\nlocalhost:5500]
    A[Android App\nKotlin / XML / Retrofit]
  end

  subgraph Backend[Backend Spring Boot :8080]
    C[Controllers REST]
    S[Services\nmétier + transactions]
    R[Repositories\nJdbcTemplate]
    SEC[Security\nJWT Filter + SecurityConfig]
    FS[FileStorageService\nuploads/]
  end

  DB[(MySQL 8.4\necochallenge)]

  W -->|HTTP JSON + Bearer JWT| C
  A -->|HTTP JSON + Bearer JWT| C
  C --> SEC
  C --> S
  S --> R
  S --> FS
  R -->|SQL JDBC| DB
  FS -->|fichiers preuves| UP[(uploads/)]
  W -->|GET /uploads/**| UP
  A -->|GET /uploads/**| UP
```

## Couches backend

| Couche | Package | Responsabilité |
|---|---|---|
| Controller | `com.ecochallenge.controller` | Endpoints REST, validation d'entrée (`@Valid`), mapping HTTP |
| DTO | `com.ecochallenge.dto.request/response` | Contrats d'entrée/sortie API |
| Service | `com.ecochallenge.service` | Règles métier, orchestration, transactions (`@Transactional`) |
| Repository | `com.ecochallenge.repository` | Accès SQL via `JdbcTemplate` |
| Model | `com.ecochallenge.model` | Objets métier (User, Challenge, Participation, etc.) |
| Security | `com.ecochallenge.security` | JWT, filtre, UserDetails, règles d'accès |
| Config | `com.ecochallenge.config` | CORS/resources web |
| Exception | `com.ecochallenge.exception` | Exceptions métier + `GlobalExceptionHandler` |

### Principes
- **Stateless** : pas de session serveur ; identité portée par JWT.
- **JDBC/JdbcTemplate** : SQL explicite, pas d'ORM.
- **Transactions** : opérations critiques (soumission, approbation/rejet, équipes) annotées `@Transactional`.
- **Idempotence** : approbation protégée par mise à jour conditionnelle + référence unique en base (`point_transactions.reference`).

## Composants principaux

```mermaid
flowchart TB
  AC[AuthController] --> AS[AuthService]
  AS --> UR[UserRepository]
  AS --> JWT[JwtUtil]

  UC[UserController] --> US[UserService]
  US --> UR

  CC[ChallengeController] --> CS[ChallengeService]
  CS --> CR[ChallengeRepository]
  CS --> US

  PC[ParticipationController] --> PS[ParticipationService]
  PS --> PR[ParticipationRepository]
  PS --> CR
  PS --> UR
  PS --> PTR[PointRepository]
  PS --> NR[NotificationRepository]
  PS --> AR[AuditLogRepository]
  PS --> FSS[FileStorageService]

  ADC[AdminController] --> JDBC[(JdbcTemplate)]
  ADC --> AR

  LC[LeaderboardController] --> PTR
  TC[TeamController] --> JDBC
  NC[NotificationController] --> NR
  FC[FavoriteController] --> JDBC
  RC[RewardController] --> JDBC
  CAT[CategoryController] --> CAR[CategoryRepository]
```

## Modèle de données (simplifié)

```mermaid
classDiagram
  class User {
    +Long id
    +String fullName
    +String email
    +String passwordHash
    +int totalPoints
  }
  class Role {
    +Long id
    +String name
  }
  class Category {
    +Long id
    +String name
  }
  class Challenge {
    +Long id
    +Long categoryId
    +String title
    +int points
    +String status
    +String difficulty
  }
  class Participation {
    +Long id
    +Long challengeId
    +Long userId
    +String status
    +int pointsAwarded
  }
  class ParticipationMedia {
    +Long id
    +Long participationId
    +String filePath
  }
  class PointTransaction {
    +Long id
    +Long userId
    +Long participationId
    +int amount
    +String reference
  }
  class Team {
    +Long id
    +String name
    +Long ownerId
  }
  class Notification {
    +Long id
    +Long userId
    +String type
    +bool isRead
  }
  class AuditLog {
    +Long id
    +Long actorId
    +String action
    +String entityType
  }

  User "1" -- "*" Participation
  Challenge "1" -- "*" Participation
  Category "1" -- "*" Challenge
  Participation "1" -- "*" ParticipationMedia
  User "1" -- "*" PointTransaction
  Participation "0..1" -- "*" PointTransaction
  User "*" -- "*" Role : user_roles
  User "*" -- "*" Team : team_members
  User "1" -- "*" Notification
  User "0..1" -- "*" AuditLog : actor
```

> Le schéma réel contient 16 tables (voir `database/schema.sql`) : `roles`, `users`, `user_roles`, `categories`, `challenges`, `participations`, `participation_media`, `participation_reviews`, `point_transactions`, `rewards`, `user_rewards`, `teams`, `team_members`, `favorites`, `notifications`, `audit_logs`.

## Flux principal — Soumission puis approbation

```mermaid
sequenceDiagram
  autonumber
  actor P as Participant (Android/Web)
  participant API as Spring Boot API
  participant SEC as JWT/Security
  participant PS as ParticipationService
  participant FS as FileStorage
  participant DB as MySQL
  actor M as Modérateur (Web)

  P->>API: POST /api/auth/login
  API->>DB: vérifie user + BCrypt
  API-->>P: JWT + profil

  P->>API: POST /api/challenges/{id}/participations (multipart files)
  API->>SEC: valide JWT
  SEC-->>API: utilisateur authentifié
  API->>PS: submit(challengeId,user,desc,files)
  PS->>DB: vérifie challenge ACTIVE + pas de doublon
  PS->>DB: INSERT participation (PENDING)
  PS->>FS: store files
  PS->>DB: INSERT participation_media
  PS->>DB: INSERT audit_log SUBMIT_PARTICIPATION
  API-->>P: 200 participation (PENDING)

  M->>API: POST /api/admin/participations/{id}/approve
  API->>SEC: vérifie rôle ADMIN/MODERATOR
  API->>PS: approve(id, moderator, comment)
  PS->>DB: UPDATE participation WHERE status=PENDING -> APPROVED
  PS->>DB: INSERT IGNORE point_transactions ref=PARTICIPATION:id:APPROVE
  alt transaction insérée (première fois)
    PS->>DB: UPDATE users.total_points += points
  else doublon (idempotence)
    PS->>DB: aucun changement de points
  end
  PS->>DB: INSERT notification PARTICIPATION_APPROVED
  PS->>DB: INSERT participation_reviews + audit_log
  API-->>M: 200 participation APPROVED
```

## Cas d'utilisation

```mermaid
flowchart LR
  participant((Participant))
  moderator((Modérateur))
  admin((Admin))

  participant --> UC1[S'inscrire / se connecter]
  participant --> UC2[Consulter défis & classement]
  participant --> UC3[Soumettre une participation + preuve]
  participant --> UC4[Voir mes participations / notifications]
  participant --> UC5[Gérer favoris / équipe]

  moderator --> UC6[Consulter participations en attente]
  moderator --> UC7[Approuver / rejeter avec commentaire]

  admin --> UC8[Gérer catégories & défis]
  admin --> UC9[Consulter dashboard & audit]
  admin --> UC10[Gérer utilisateurs/récompenses - consultation]

  moderator -. inclut droits .-> participant
  admin -. inclut droits .-> moderator
```

## Déploiement local (développement)

```mermaid
flowchart TB
  Dev[Machine développeur Windows]
  Dev --> MySQL[(MySQL local :3306)]
  Dev --> API[Spring Boot :8080]
  Dev --> WEB[Python http.server :5500\nweb/]
  Dev --> AND[Android Studio / Émulateur\nconsomme API]
  API --> MySQL
  API --> UPL[uploads/ local]
  WEB --> API
  AND --> API
```

## Points d'attention

- **Sécurité** : JWT secret et mot de passe DB doivent venir de variables d'environnement.
- **CORS** : origines configurables (`app.cors.allowed-origins`).
- **Uploads** : limités par Spring (`5MB` fichier, `20MB` requête) ; stockage local non adapté à un multi-instance sans volume partagé.
- **Cohérence points** : la logique d'approbation est transactionnelle et idempotente (référence unique). C'est le mécanisme clé à préserver lors des évolutions.