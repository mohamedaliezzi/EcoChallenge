# Architecture — EcoChallenge 2.0

## Vue globale

EcoChallenge 2.0 suit une architecture client-serveur classique :

- **Clients** : espace d'administration web (`web/`), site public (`website/`) et application Android (Kotlin/XML).
- **Backend** : API REST Spring Boot (stateless, JWT).
- **Persistance** : MySQL 8.4.
- **Stockage fichiers** : système de fichiers local (`uploads/`), lu uniquement via l'endpoint sécurisé `GET /api/participations/{participationId}/media/{mediaId}` (accès propriétaire / modérateur / admin).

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
  C -->|GET /api/participations/{id}/media/{mediaId}| FS
  FS -->|Resource + nosniff| W
  FS -->|Resource + nosniff| A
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
- **JDBC/JdbcTemplate** : SQL explicite, pas d'ORM. **Aucun SQL direct dans les contrôleurs** (LOT 4) : tout passe par un repository puis un service.
- **Transactions** : opérations critiques (soumission, approbation/rejet, équipes, échange de récompenses, ajustement de points, gamification) annotées `@Transactional`.
- **Idempotence** : références uniques en base pour `point_transactions` (`PARTICIPATION:{id}:APPROVE`, `REDEMPTION:...`, `ADJUST:...`) et `user_xp_transactions`, `user_badges`.
- **Réponses uniformes** : erreurs `{timestamp,status,error,message,path}`, y compris 401/403 JSON.
- **Gamification découplée** : `GamificationService` est appelé après approbation ; l'impact n'est calculé que si une source documentée existe.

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

  GS[GamificationService] --> GR[GamificationRepository]
  PS --> GS

  ADC[AdminController] --> ADS[AdminService]
  ADS --> ADR[AdminRepository]
  ADS --> AR

  LC[LeaderboardController] --> LS[LeaderboardService]
  LS --> PTR
  LS --> TR[TeamRepository]

  TC[TeamController] --> TS[TeamService]
  TS --> TR

  NC[NotificationController] --> NS[NotificationService]
  NS --> NR

  FC[FavoriteController] --> FSVC[FavoriteService]
  FSVC --> FR[FavoriteRepository]

  RC[RewardController] --> RS[RewardService]
  RS --> RR[RewardRepository]
  RS --> PTR

  UMC[UserController/AdminUserController] --> UMS[UserManagementService]
  UMS --> UR
  UMC --> PSVC[PointService]
  PSVC --> PTR

  GC[GamificationController] --> GS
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

> Le schéma réel (voir `database/schema.sql` et `backend/src/main/resources/db/migration/V1`→`V7`) contient les 16 tables initiales (`roles`, `users`, `user_roles`, `categories`, `challenges`, `participations`, `participation_media`, `participation_reviews`, `point_transactions`, `rewards`, `reward_redemptions` + vue de compatibilité `user_rewards`, `teams`, `team_members`, `favorites`, `notifications`, `audit_logs`), les 9 tables de gamification/impact (`V3`), les snapshots reproductibles (`V4`), les tables de sécurité/jetons (`V5` : `user_token_versions`, `refresh_tokens`, `revoked_access_tokens`, `password_reset_tokens`), les missions (`V6` : `missions`, `mission_progress`) et les extensions P2 (`V7` : `user_notification_preferences`, `team_invitations`, `challenge_media`, `seasons`, `season_rankings`).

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
  PS->>GS: onParticipationApproved(user, participation, challenge, points)
  GS->>DB: INSERT IGNORE user_xp_transactions + UPDATE user_levels
  GS->>DB: UPDATE user_streaks + INSERT IGNORE user_badges
  GS->>DB: calcul impact UNIQUEMENT si facteur documenté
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
  admin --> UC10[Gérer utilisateurs, rôles, points et récompenses]
  admin --> UC11[Configurer facteurs d'impact documentés]
  participant --> UC12[Voir XP, badges, statistiques et impact]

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
- **Médias** : `/uploads/**` n'est plus servi statiquement ; le endpoint authentifié applique `X-Content-Type-Options: nosniff`. Les clients Android/Web doivent migrer leurs URL.
- **Impact** : aucun indicateur chiffré n'est produit sans valeur et source documentées côté admin.
- **Migrations** : Flyway désactivé par défaut (`FLYWAY_ENABLED=false`) ; V1→V7 testés sur `ecochallenge_flyway_test`, jamais appliqués à une base de production sans sauvegarde.

## Évolutions LOT B → LOT I

```mermaid
flowchart TB
  subgraph HTTP[Filtres HTTP dans l'ordre]
    RL[RateLimitFilter\n429 JSON]
    JWT[JwtAuthFilter\nJWT + tv + jti + enabled]
    SC[SecurityConfig\n/api/** + /api/v1/**]
    RL --> JWT --> SC
  end
  subgraph DOM[Services métier]
    TS[TokenService\nrefresh rotation / révocation famille]
    MS[MissionService\nprogression serveur + récompenses idempotentes]
    GS[GamificationService\nXP / niveaux / badges / streaks]
    ISS[ImpactService\nsnapshot figé + facteur versionné]
    LBS[LeaderboardService\npoint_transactions + périodes]
    SS[SeasonService\nclassement saisonnier calculé]
    NPS[NotificationPreferenceService\nconsentement push sans livraison]
    TIS[TeamInvitationService\ninvitations + appartenance unique]
    CMS[ChallengeMediaService\ngalerie + même FileStorageService]
    RS[RewardService\nreward_redemptions + stock atomique]
  end
  subgraph DATA[MySQL 8.4]
    SOT[(point_transactions\nsource de vérité points)]
    XP[(user_xp_transactions\nsource de vérité XP)]
    IMP[(user_impact\nsnapshot complet)]
    MIS[(missions / mission_progress)]
    SEC[(refresh_tokens /\nrevoked_access_tokens /\nuser_token_versions)]
    P2[(seasons / season_rankings /\nteam_invitations /\nchallenge_media /\nuser_notification_preferences)]
    RED[(reward_redemptions\nvue user_rewards)]
  end
  TS --> SEC
  MS --> MIS
  MS --> SOT
  MS --> XP
  GS --> XP
  ISS --> IMP
  LBS --> SOT
  SS --> SOT
  SS --> XP
  SS --> P2
  NPS --> P2
  TIS --> P2
  CMS --> P2
  RS --> RED
  RS --> SOT
```

### Principes ajoutés
- **Reproductibilité impact** : `recordImpact()` fige `factor_code`, `factor_label`, `factor_unit`, `factor_value`, `factor_version`, `factor_source` dans `user_impact` ; une mise à jour du facteur ne réécrit pas l'historique.
- **Séparation temps JVM / MySQL** : toute expiration de jeton est écrite avec `FROM_UNIXTIME(?)` et lue avec `expires_at > NOW()` en SQL ; `LocalDateTime` Java n'est jamais comparé à l'horloge MySQL.
- **Idempotence multi-sources** : `point_transactions.reference`, `user_xp_transactions.reference`, `user_badges` et `mission_progress.completed_at` protègent les crédits contre les doubles appels et la concurrence.
- **Pagination** : `PaginationUtil` (whitelist de colonnes, `page`, `size`, `sort`, `totalElements`, `totalPages`, `content`) utilisée sur `/api/v1/**` ; `/api/**` conserve ses contrats tableaux avec pagination opt-in.
- **Arbitrage P1/P2** : `reward_redemptions` est la seule table physique d'échange ; `user_rewards` est une vue de compatibilité. `seasons`/`season_rankings`, `team_invitations`, `challenge_media` et `user_notification_preferences` sont adossés à des services/endpoints réels, sans donnée fictive ni push simulé.
- **CI** : `.github/workflows/backend-ci.yml` exécute JDK 17 + service MySQL 8.4 + `mvn -B clean test` puis vérifie que le nombre de migrations Flyway appliquées sur `ecochallenge_flyway_test` correspond aux fichiers `V*.sql`.

## Clients web

Les deux sites sont en HTML, CSS et JavaScript sans dépendance ni étape de build. Ils partagent leurs couleurs et leur typographie (`css/tokens.css`), leurs icônes (`js/icons.js`, Lucide, licence ISC) et leur relief en courbes de niveau (`js/contours.js`). Ces fichiers sont identiques dans les deux dossiers : toute modification doit être reportée dans l'autre.

| Fichier de `web/js/` | Rôle |
|---|---|
| `config.js` | Adresse de l'API |
| `api.js` | Appels HTTP, session (`sessionStorage`), renouvellement unique du jeton, messages d'erreur en français |
| `ui.js` | Gabarits qui échappent toutes les valeurs, tableaux paginés par le serveur, fenêtres, formulaires, messages |
| `charts.js` | Courbe et barres en SVG, avec tableau équivalent |
| `pages/*.js` | Une page par espace |
| `app.js` | Navigation selon le rôle, thème, connexion et déconnexion |

`website/` contient une page HTML par rubrique, lisible par les moteurs de recherche, et `js/site.js` pour les données et les formulaires. Il n'appelle que les endpoints publics, sauf l'espace personnel qui demande une connexion. Un modérateur ou un administrateur qui se connecte sur le site est dirigé vers l'espace d'administration.
