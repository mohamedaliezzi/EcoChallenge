# EcoChallenge 2.0

EcoChallenge 2.0 est une plateforme de gamification écologique permettant de proposer des défis, de soumettre des preuves de participation, de modérer les preuves, d'attribuer des points de façon fiable et de consulter un classement. Le projet fournit une API Spring Boot, un panneau web d'administration (HTML/CSS/JS) et une application Android native (Kotlin/XML) consommant la même API.

> **Statut du livrable (local, 2026-12-20)** : backend, base MySQL, web admin et source Android sont présents dans ce dépôt. L'intégration API a été vérifiée par curl et par tests backend automatisés (4/4 PASS). Le panneau web a été vérifié dans le navigateur (login/dashboard + navigation réelle + CRUD défis/catégories + modération avec action d'approbation). L'APK Android debug a été compilé localement (`assembleDebug` réussi, SDK temporaire) ; l'exécution sur émulateur/appareil n'a **pas** été réalisée. Aucun dépôt Git/push GitHub n'a été effectué dans cet environnement (GitHub CLI `gh` non installé).

## Fonctionnalités

### Authentification & rôles
- Inscription / connexion JWT (`/api/auth/register`, `/api/auth/login`, `/api/auth/me`).
- Mots de passe hashés avec BCrypt.
- Rôles : `PARTICIPANT`, `MODERATOR`, `ADMIN`.
- Contrôle d'accès par rôle côté API (Spring Security).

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

### Gamification
- Transactions de points (`point_transactions`) et total utilisateur.
- Classement utilisateurs (`/api/leaderboard?period=all|week|month`).
- Classement équipes (`/api/leaderboard/teams`).
- Récompenses (`/api/rewards`, `/api/rewards/me`).

### Social / engagement
- Équipes : liste, création, détail, rejoindre, quitter.
- Favoris : liste, ajout, suppression.
- Notifications : liste, marquer comme lue.

### Administration
- Dashboard agrégé (`/api/admin/dashboard`).
- Journal d'audit (`/api/admin/audit-logs`).

## Stack technique

| Couche | Technologie |
|---|---|
| Backend | Java 17, Spring Boot 3.3.5, Spring Web, Spring Security, Spring Validation, JDBC (JdbcTemplate), MySQL Connector/J |
| Auth | JWT (jjwt), BCrypt |
| Base de données | MySQL 8.4, script SQL (`schema.sql` + `data.sql`) |
| Web admin | HTML5, CSS3, JavaScript vanilla, Fetch API, servi par `python -m http.server` |
| Mobile | Kotlin, XML Views, Retrofit, ViewBinding, EncryptedSharedPreferences (source) |
| Build | Maven (`mvnw.cmd` / Maven local), Gradle 8.7 / Android SDK 34 (build debug vérifié localement) |

## Architecture

Voir [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) pour les diagrammes et le détail des couches.

Résumé :
- **Android / Web** → appels HTTP JSON/JWT → **API Spring Boot** → **JdbcTemplate** → **MySQL**.
- Fichiers de preuve stockés localement dans `uploads/` (configurable via `UPLOAD_DIR`) et servis via `/uploads/**`.

## Prérequis

- Java 17+ (JDK)
- MySQL 8.x (local)
- Maven 3.9+ **ou** utiliser un Maven installé localement
- Python 3 (pour servir le dossier `web/` en local)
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
SERVER_PORT=8080
UPLOAD_DIR=uploads
CORS_ALLOWED_ORIGINS=http://localhost:5500,http://127.0.0.1:5500,http://localhost:3000,http://localhost:8081
```

> Ne commitez jamais de vrai secret. Le fichier `.env.example` ne contient que des placeholders.

### 3) Lancer le backend

```bash
cd backend
# Windows (si mvnw fonctionnel)
mvnw.cmd spring-boot:run
# ou Maven installé
mvn spring-boot:run
```

API : `http://localhost:8080`.

### 4) Lancer le web admin

```bash
cd web
python -m http.server 5500
```

Ouvrir : `http://localhost:5500/login.html`.

### 5) Android (source / APK debug)

- Ouvrir le dossier `android/` dans Android Studio.
- Configurer l'URL API (émulateur : `http://10.0.2.2:8080/`, appareil physique : IP LAN du PC).
- Synchroniser Gradle puis lancer sur émulateur/appareil.

Build local vérifié (2026-12-20) : `gradle -p android assembleDebug` (Gradle 8.7, SDK temporaire non committé) → **BUILD SUCCESSFUL**. APK généré : `android/app/build/outputs/apk/debug/app-debug.apk` (7 738 385 octets). L'exécution sur émulateur/appareil reste **à faire**.

## Initialisation base de données

- `database/schema.sql` : crée la base `ecochallenge` et les 16 tables (roles, users, user_roles, categories, challenges, participations, participation_media, participation_reviews, point_transactions, rewards, user_rewards, teams, team_members, favorites, notifications, audit_logs).
- `database/data.sql` : insère rôles, comptes démo, catégories, défis, participations, preuves seed, avis, transactions de points, récompenses, équipes, favoris, notifications, audit.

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

## Limitations connues

- Pas de pagination/tri serveur avancé sur toutes les listes.
- Stockage des preuves en local (pas S3/CDN).
- Pas de flux de réinitialisation de mot de passe / vérification email.
- APK Android debug compilé localement, mais **exécution émulateur/appareil non réalisée**.
- Pas de pipeline CI.
- GitHub CLI absent et **aucun push/PR/issue GitHub réalisé** depuis cet environnement.
- Les secrets ne doivent être fournis que via variables d'environnement / `.env` local non versionné.
