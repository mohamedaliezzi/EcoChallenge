# EcoChallenge 2.0

EcoChallenge 2.0 est une plateforme de gamification écologique permettant de proposer des défis, de soumettre des preuves de participation, de modérer les preuves, d'attribuer des points de façon fiable et de consulter un classement. Le projet fournit une API Spring Boot, un espace d'administration web, un site public et une application Android native (Kotlin/XML) qui consomment la même API.

> **État au 23/12/2026** : backend finalisé, application Android, espace d'administration web et site public réalisés selon le cahier des charges 2.0 Premium Emerald. **71 tests backend automatisés réussis** sur bases MySQL isolées. Le détail des vérifications figure dans le [rapport de tests](docs/TEST_REPORT.md).

## Fonctionnalités

### Authentification & rôles
- Inscription / connexion JWT (`/api/auth/register`, `/api/auth/login`, `/api/auth/me`).
- Refresh token opaque avec rotation + détection de réutilisation, `jti` révocable, version de jeton (`tv`), logout global, réinitialisation de mot de passe à usage unique (`/api/auth/**`).
- Mots de passe hashés avec BCrypt, rate limiting HTTP sur login/endpoints sensibles (429 JSON uniforme).
- Rôles : `PARTICIPANT`, `MODERATOR`, `ADMIN`.
- Contrôle d'accès par rôle côté API (Spring Security), horloge MySQL pour toutes les expirations de jetons.

### Défis & catégories
- Consultation publique des défis et catégories.
- Filtres défis : `status`, `categoryId`, `difficulty`, `q`.
- CRUD admin catégories et défis.

### Participations & modération
- Soumission d'une participation avec description et preuves (upload multipart, champ `files`).
- Consultation de ses participations / détail.
- File de modération admin/modérateur (pending / all).
- Approbation / rejet avec commentaire.
- Attribution de points **idempotente** lors de l'approbation (transaction + contrainte unique de référence).

### Points, récompenses et gamification
- Transactions de points idempotentes, historique `/api/me/points/history`, solde `/api/me/points`, ajustement admin.
- Échange de récompenses transactionnel (solde + stock + transaction `SPEND` uniques) : `POST /api/rewards/{id}/redeem`.
- XP, niveaux, badges, séries, statistiques personnelles : `/api/me/progression`, `/api/me/xp`, `/api/me/badges`, `/api/me/streak`, `/api/me/stats`.
- Impact écologique **reproductible** : snapshot complet (`factor_code`, `factor_label`, `factor_unit`, `factor_value`, `factor_version`, `factor_source`) figé dans `user_impact`, backfill non destructif depuis `impact_factors` ; `/api/me/impact`, `/api/me/impact/history`.
- Missions temporaires, progression calculée serveur et récompenses idempotentes (`/api/v1/missions`, `/api/v1/me/missions`).
- Classement utilisateurs et équipes par période (`period=all|week|month`) calculé sur `point_transactions`, avec pagination complète sur `/api/v1/leaderboard` et `/api/v1/leaderboard/teams`.

### Social / engagement
- Équipes : liste, création, détail, rejoindre, quitter + invitations et statuts (`/api/v1/teams/{id}/invitations`).
- Favoris : liste, ajout, suppression.
- Notifications internes : liste, marquer comme lue ; préférences et consentement push (`/api/v1/notifications/preferences`), **sans livraison push fictive** (phase ultérieure §14.2).
- Galerie des défis (`/api/v1/challenges/{id}/media`) et saisons/classements saisonniers calculés (`/api/v1/seasons`).

### Espace d'administration (`web/`)
- Onze espaces : tableau de bord, modération, analyses, défis, catégories, récompenses, utilisateurs, équipes, notifications, audit et sécurité, paramètres. Les modérateurs ne voient que les espaces auxquels ils ont droit.
- File de modération avec aperçu des preuves, motifs de refus préremplis et raccourcis clavier (`A`, `R`, `J`, `K`).
- Tableaux paginés, triés et filtrés par le serveur, thèmes sombre et clair, affichage mobile.

### Site public (`website/`)
- Accueil, défis ouverts, fonctionnement, impact et méthode, communauté, récompenses, questions fréquentes, contact, inscription, espace personnel, pages légales.
- Uniquement des totaux agrégés : aucun nom, aucune ville et aucune preuve de participant n'est publié.

### Profil & administration
- Profil, changement de mot de passe (`POST /api/users/me/change-password`).
- Gestion admin des utilisateurs : filtres `q/enabled/role`, activation, rôles, ajustement de points (`/api/admin/users`).
- Dashboard agrégé, analytics filtrables (`/api/admin/analytics?period=all|week|month`), journal d'audit paginé par `limit`.
- Réponses d'erreur HTTP uniformes `{timestamp,status,error,message,path}` (401/403 JSON).

## Stack technique

| Couche | Technologie |
|---|---|
| Backend | Java 17, Spring Boot 3.3.5, Spring Web, Spring Security, Spring Validation, JDBC (JdbcTemplate), MySQL Connector/J |
| Auth | JWT (jjwt), BCrypt |
| Base de données | MySQL 8.4, script SQL (`schema.sql` + `data.sql`) + migrations Flyway `V1`→`V9` |
| CI | GitHub Actions `.github/workflows/backend-ci.yml` (JDK 17, service MySQL 8.4, `mvn clean test`, vérification Flyway) |
| Web admin et site public | HTML5, CSS3, JavaScript sans dépendance ni étape de build, servis par `python -m http.server` |
| Mobile | Kotlin, XML Views, Retrofit, ViewBinding, EncryptedSharedPreferences (source) |
| Build | Maven (`mvnw.cmd` / Maven local), Gradle 8.7 / Android SDK 34 (build debug vérifié localement) |

## Architecture

Voir [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) pour les diagrammes et le détail des couches.

Résumé :
- **Android / Web** → appels HTTP JSON/JWT → **API Spring Boot** → **JdbcTemplate** → **MySQL**.
- Fichiers de preuve stockés localement dans `uploads/` (configurable via `UPLOAD_DIR`) et servis via l'endpoint sécurisé `GET /api/participations/{participationId}/media/{mediaId}` (plus d'exposition statique publique `/uploads/**`).
- **Versionnement** : les routes cibles `/api/v1/**` du cahier sont disponibles sur les contrôleurs réels, en parallèle des routes `/api/**` conservées pour compatibilité (correspondance complète dans [`docs/API_DOCUMENTATION.md`](docs/API_DOCUMENTATION.md)).

## Prérequis

- Java 17+ (JDK)
- MySQL 8.x (local)
- Maven 3.9+ **ou** utiliser un Maven installé localement
- Python 3 (pour servir les dossiers `web/` et `website/` en local)
- Android Studio + Android SDK (pour compiler/lancer l'app Android sur un poste étudiant ; un build debug a déjà été validé localement avec un SDK temporaire)

## Installation & configuration

Guide détaillé : [`docs/INSTALLATION.md`](docs/INSTALLATION.md).

### 1) Base de données

```bash
mysql -u root -p < database/schema.sql
mysql -u root -p < database/data.sql
```

### 2) Variables d'environnement backend

Copier `.env.example` en `.env` (ou exporter les variables) :

```dotenv
DB_URL=jdbc:mysql://localhost:3306/ecochallenge?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
DB_USERNAME=root
DB_PASSWORD=your_password
JWT_SECRET=change-this-to-a-long-random-secret-at-least-32-chars
JWT_EXPIRATION_MS=86400000
FLYWAY_ENABLED=false
SERVER_PORT=8080
UPLOAD_DIR=uploads
CORS_ALLOWED_ORIGINS=http://localhost:5500,http://127.0.0.1:5500,http://localhost:3000,http://localhost:8081
```

> Ne commitez jamais de vrai secret. Le fichier `.env.example` ne contient que des placeholders.
> `JWT_SECRET` est **obligatoire** (≥ 32 caractères) : le backend refuse de démarrer sans lui.
> `FLYWAY_ENABLED` reste `false` par défaut ; voir [`docs/INSTALLATION.md`](docs/INSTALLATION.md) avant activation (sauvegarde requise).

### 3) Lancer le backend

```bash
cd backend
# Windows (si mvnw fonctionnel)
mvnw.cmd spring-boot:run
# ou Maven installé
mvn spring-boot:run
```

API : `http://localhost:8080`.

### 4) Lancer l'espace d'administration et le site public

Dans deux terminaux, depuis la racine du projet :

```bash
python -m http.server 5500 --directory web
python -m http.server 3000 --directory website
```

- Administration : `http://localhost:5500`
- Site public : `http://localhost:3000`

### 5) Android (source / APK debug)

- Ouvrir le dossier `android/` dans Android Studio.
- Configurer l'URL API (émulateur : `http://10.0.2.2:8080/`, appareil physique : IP LAN du PC).
- Synchroniser Gradle puis lancer sur émulateur/appareil.

Build local vérifié (2026-12-20) : `gradle -p android assembleDebug` (Gradle 8.7, SDK temporaire non committé) → **BUILD SUCCESSFUL**. APK généré : `android/app/build/outputs/apk/debug/app-debug.apk` (7 738 385 octets). L'exécution sur émulateur/appareil reste **à faire**.

## Initialisation base de données

- `database/schema.sql` : crée la base `ecochallenge` et les tables métier (16 initiales + 9 gamification/impact + `missions`/`mission_progress` + 3 tables sécurité/jetons + extensions P2 + vue de compatibilité `user_rewards` sur `reward_redemptions`).
- `database/data.sql` : données de démonstration. Un script équivalent pour la base de test est fourni dans `backend/src/test/resources/test-data.sql`.
- Migrations Flyway `V1` (baseline non destructif), `V2` (contraintes d'intégrité), `V3` (gamification/impact), `V4` (reproductibilité impact), `V5` (sécurité jetons), `V6` (missions), `V7` (extensions P2 + arbitrage `reward_redemptions` / `user_rewards`), `V8` (libellés français), `V9` (ordre des catégories, période et conditions des récompenses, messages de contact) dans `backend/src/main/resources/db/migration/`. Flyway reste désactivé par défaut ; voir [`docs/INSTALLATION.md`](docs/INSTALLATION.md).

## Comptes de démonstration

Mot de passe commun (données seed) : `Password123!`

| Rôle | Email |
|---|---|
| Admin | `admin@ecochallenge.local` |
| Modérateur | `moderator@ecochallenge.local` |
| Participant | `ali@ecochallenge.local` |
| Participant | `sara@ecochallenge.local` |
| Participant | `youssef@ecochallenge.local` |

## Documentation

- [API](docs/API_DOCUMENTATION.md)
- [Architecture](docs/ARCHITECTURE.md)
- [Décisions techniques](docs/TECHNICAL_DECISIONS.md)
- [Installation](docs/INSTALLATION.md)
- [Guide de test](docs/TEST_GUIDE.md)
- [Rapport de tests](docs/TEST_REPORT.md)
- [Cahier des charges](docs/CAHIER_DES_CHARGES.md)
- [Répartition équipe / handoff](docs/TEAM_HANDOFF.md)
- [Tâches équipe](docs/TEAM_TASKS.md)
- [Guide de démo](docs/DEMO_GUIDE.md)
- [Rapport final](docs/FINAL_REPORT.md)

## Limitations connues & décisions à confirmer

- Pagination : contrat complet `page/size/sort/totalElements/totalPages/content` et tri en whitelist sur `/api/v1/**` (ainsi que sur les endpoints legacy opt-in) ; les routes `/api/**` historiques restent en tableaux pour préserver les clients existants.
- Stockage des preuves en local (pas S3/CDN). Les URLs `/uploads/**` ne sont plus publiques : les clients doivent utiliser l'endpoint média authentifié.
- Impact écologique non calculé tant que l'administrateur n'a pas renseigné valeur + source d'un facteur (aucun chiffre inventé) ; les calculs existants restent reproductibles via le snapshot figé.
- Livraison email de reset : abstraction `logging` par défaut (aucun secret exposé) ou `in-memory` en test/dev ; pas d'envoi SMTP réel configuré. **Notifications push** : prérequis (préférences + consentement) uniquement, livraison reportée à une phase ultérieure (§14.2).
- `reward_redemptions` est la table canonique ; `user_rewards` est une vue de compatibilité en lecture seule (une seule ligne physique par échange).
- Un compte ne peut pas encore être supprimé depuis l'interface : la demande passe par le formulaire de contact.
- Avant une mise en ligne, remplacer les adresses de `web/js/config.js` et `website/js/config.js` par les adresses HTTPS publiques et les ajouter à `CORS_ALLOWED_ORIGINS`.
- Les secrets ne doivent être fournis que via variables d'environnement / `.env` local non versionné.
