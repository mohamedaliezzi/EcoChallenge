# Installation — EcoChallenge 2.0

Ce guide décrit l'installation locale du projet (backend, base MySQL, espace d'administration, site public et application Android).

## 1. Prérequis

| Outil | Version recommandée | Remarque |
|---|---|---|
| Java JDK | 17+ | Requis pour Spring Boot 3.3.5 |
| MySQL | 8.x (testé avec 8.4) | Base locale |
| Maven | 3.9+ | Ou Maven installé localement ; `mvnw.cmd` est présent |
| Python | 3.x | Pour servir le web admin statique |
| Android Studio + SDK | Récent | Uniquement pour compiler/lancer l'app mobile sur un poste étudiant |
| Navigateur | Chrome/Edge/Firefox | Pour le panneau web |

> Vérification rapide :
> ```bash
> java -version
> mvn -version
> mysql --version
> python --version
> ```

## 2. Cloner / ouvrir le projet

Le projet doit être placé dans un dossier local (ex. `C:\Users\<user>\Documents\EcoChallenge`).

Structure utile :

```text
EcoChallenge/
  backend/
  web/       (espace d'administration)
  website/   (site public)
  android/
  database/
  docs/
  .env.example
```

## 3. Base de données MySQL

### 3.1 Créer le schéma

Depuis la racine du projet :

```bash
mysql -u root -p < database/schema.sql
```

Le script :
- supprime/recrée la base `ecochallenge` ;
- crée les tables métier (16 initiales + 9 gamification/impact + 3 sécurité/jetons + 2 missions + 5 extensions P2), la table canonique `reward_redemptions` et la vue de compatibilité `user_rewards` ;
- ajoute contraintes/index.

> **Attention** : ce script est destructif (`DROP DATABASE`). Ne l'exécuter que sur un environnement de développement ou de test.

### 3.2 Charger les données de démonstration

```bash
mysql -u root -p < database/data.sql
```

Le script insère :
- rôles (`PARTICIPANT`, `MODERATOR`, `ADMIN`) ;
- 5 utilisateurs de démo (mot de passe seed : `Password123!`) ;
- catégories, défis, participations, médias seed, reviews, transactions de points, récompenses, équipes, favoris, notifications, logs d'audit.

### 3.3 Vérification rapide

```sql
USE ecochallenge;
SHOW TABLES;
SELECT email, total_points FROM users;
SELECT status, COUNT(*) FROM participations GROUP BY status;
```

## 4. Configuration backend

### 4.1 Variables d'environnement

Copier le modèle :

```bash
# PowerShell
Copy-Item .env.example .env
```

Puis adapter `.env` localement (ne pas committer de secrets) :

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

### 4.2 Notes de configuration

- `DB_PASSWORD` : mot de passe MySQL local.
- `JWT_SECRET` : chaîne longue et aléatoire (>= 32 caractères). **Obligatoire** : sans valeur, le backend refuse de démarrer (`JWT secret is missing`).
- `FLYWAY_ENABLED` : `false` par défaut. Les migrations `V1`→`V9` sont dans `backend/src/main/resources/db/migration/` :
  - `V1__baseline_schema.sql` : baseline non destructif ;
  - `V2__integrity_constraints.sql` : contraintes `CHECK` (peut échouer si des données legacy les violent : corriger avant relance) ;
  - `V3__gamification_impact.sql` : gamification/impact (`CREATE TABLE IF NOT EXISTS` / `INSERT IGNORE`) ;
  - `V4__impact_reproducibility.sql` : colonnes snapshot + backfill non destructif depuis `impact_factors` ;
  - `V5__security_tokens.sql` : refresh/reset tokens opaque, `tv`, révocation `jti` ;
  - `V6__missions.sql` : `missions` / `mission_progress` ;
  - `V7__p2_extensions.sql` : `RENAME TABLE user_rewards TO reward_redemptions` + vue `user_rewards`, préférences/consentement, invitations, médias défis, saisons ;
  - `V8__french_labels.sql` : accents des libellés fournis avec le projet ;
  - `V9__web_extensions.sql` : `categories.sort_order`, période et conditions des récompenses, table `contact_messages`.
  Sur une base existante, **faire une sauvegarde** puis activer ; Flyway utilisera `baseline-on-migrate` (version 1). V1/V2/V3 ne sont jamais modifiés.

**Mettre à jour une base existante sans perdre les données** (PowerShell, depuis `backend/`, après sauvegarde) :

```powershell
$env:FLYWAY_ENABLED="true"
mvn spring-boot:run
```

Les migrations manquantes s'appliquent au démarrage. La variable ne vaut que pour ce terminal.

### 4.3 Tester les migrations sur une base isolée

```bash
# 1) Base vierge, sans toucher à ecochallenge ni ecochallenge_test
mysql -u root -p -e "DROP DATABASE IF EXISTS ecochallenge_flyway_test;"
# 2) Lancer le test dédié (Flyway activé uniquement pour ce test)
cd backend
mvn test -Dtest=FlywayIsolatedIntegrationTest
```

Le test vérifie l'application de V1→V9, la présence des tables de gamification/sécurité/missions/P2, la vue `user_rewards` et la contrainte `uq_team_members_user`. Un avertissement Flyway indiquant que MySQL 8.4 est plus récent que la version validée (8.1) est attendu et non bloquant.

### 4.4 Variables de sécurité additionnelles (optionnelles)

```dotenv
REFRESH_TOKEN_EXPIRATION_MS=604800000
PASSWORD_RESET_EXPIRATION_MINUTES=15
PASSWORD_RESET_DELIVERY=logging
RATE_LIMIT_MAX_ATTEMPTS=10
RATE_LIMIT_WINDOW_SECONDS=60
```

- `PASSWORD_RESET_DELIVERY=logging` (défaut) journalise un lien sans exposer de secret ; `in-memory` est réservé aux tests/dev. Aucun SMTP n'est configuré.
- `RATE_LIMIT_*` : limite HTTP renvoyant `429` JSON uniforme sur login/refresh/reset.
- Toutes les expirations de jetons utilisent l'horloge MySQL (`NOW()` / `FROM_UNIXTIME`) ; `serverTimezone=UTC` dans `DB_URL` doit rester cohérent avec la configuration MySQL.
- `UPLOAD_DIR` : dossier local des preuves (relatif au backend ou absolu). Les fichiers ne sont plus servis via `/uploads/**` mais via `GET /api/participations/{participationId}/media/{mediaId}` (JWT requis).
- `CORS_ALLOWED_ORIGINS` : inclure l'origine du web admin.

Le backend lit ces valeurs via `backend/src/main/resources/application.yml`.

## 5. Lancer le backend

Depuis `backend/` :

```bash
# Option A : wrapper Maven (Windows)
mvnw.cmd spring-boot:run

# Option B : Maven installé
mvn spring-boot:run

# Option C : build puis jar
mvn clean package -DskipTests
java -jar target/*.jar
```

API disponible sur : `http://localhost:8080`.

### Vérification

```bash
curl http://localhost:8080/api/categories
```

Réponse attendue : liste JSON des catégories.

## 6. Lancer l'espace d'administration et le site public

Dans deux terminaux, depuis la racine du projet :

```bash
python -m http.server 5500 --directory web
python -m http.server 3000 --directory website
```

- Administration : `http://localhost:5500`
- Site public : `http://localhost:3000`

Comptes de test :
- `admin@ecochallenge.local` / `Password123!`
- `moderator@ecochallenge.local` / `Password123!`

> Les deux sites appellent l'API sur le port 8080 de la machine qui les sert. Pour une autre adresse, modifier `web/js/config.js` et `website/js/config.js`, puis ajouter l'origine à `CORS_ALLOWED_ORIGINS`.

## 7. Android (source / build)

> **État vérifié (2026-12-20)** : le build DEBUG a été validé localement avec un SDK temporaire non committé (`gradle -p android assembleDebug`, Gradle 8.7) → **BUILD SUCCESSFUL**. APK : `android/app/build/outputs/apk/debug/app-debug.apk` (7 738 385 octets). L'exécution sur émulateur/appareil n'a pas été réalisée dans cet environnement.

Procédure attendue sur un poste étudiant :

1. Ouvrir Android Studio.
2. Ouvrir le dossier `android/`.
3. Installer/configurer Android SDK via Android Studio / SDK Manager (API 34 recommandée, conforme au projet).
4. Laisser Gradle synchroniser le projet.
5. Configurer l'URL de base de l'API :
   - émulateur Android : `http://10.0.2.2:8080/`
   - appareil physique : `http://<IP_LAN_DU_PC>:8080/`
6. Vérifier que le backend est démarré et accessible depuis l'appareil/émulateur.
7. Lancer l'application sur un émulateur ou un appareil.

### Permissions / points à vérifier
- Accès réseau (Internet).
- Upload multipart des preuves (champ `files`).
- Stockage sécurisé du token (EncryptedSharedPreferences).

## 8. Dépannage

### Port 8080 déjà utilisé
Changer `SERVER_PORT` dans `.env` et relancer le backend.

### Erreur DB / authentification MySQL
- vérifier que MySQL tourne ;
- vérifier `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` ;
- vérifier que `schema.sql` puis `data.sql` ont été exécutés.

### CORS depuis le web
Ajouter l'origine web dans `CORS_ALLOWED_ORIGINS` (ex. `http://localhost:5500`).

### Tests en échec avec « Unknown column » ou « Table doesn't exist »
La base `ecochallenge_test` date d'une version antérieure du schéma. Elle ne contient que des données de test : la supprimer (`DROP DATABASE ecochallenge_test;`), la recréer (`CREATE DATABASE ecochallenge_test;`), puis relancer `mvn test`.

### 401 sur endpoints protégés
- se reconnecter pour obtenir un JWT valide ;
- envoyer `Authorization: Bearer <token>`.

### Upload en échec
- vérifier que le champ multipart s'appelle `files` ;
- vérifier la taille (max 5MB/fichier, 20MB requête) ;
- vérifier que le dossier `UPLOAD_DIR` est inscriptible.

### Maven indisponible
Installer Maven ou utiliser une installation locale. Dans l'environnement de vérification, Maven a été utilisé localement ; sur un poste standard, préférer une installation standard et l'ajout au PATH.

## 9. CI GitHub Actions (LOT H)

`.github/workflows/backend-ci.yml` s'exécute sur `push`/`pull_request` touchant `backend/**`, `database/**` ou le workflow lui-même (et `workflow_dispatch`) :
- JDK 17 (Temurin), cache Maven ;
- service `mysql:8.4` avec `MYSQL_ROOT_PASSWORD=root`, `MYSQL_DATABASE=ecochallenge_test` et healthcheck ;
- `mvn -B clean test` dans `backend/` (bases isolées `ecochallenge_test` et `ecochallenge_flyway_test`) ;
- vérification que `flyway_schema_history.success=1` sur `ecochallenge_flyway_test` contient exactement autant de versions que de fichiers `V*.sql`.

Aucun job Android/Web n'est défini pour le moment.
