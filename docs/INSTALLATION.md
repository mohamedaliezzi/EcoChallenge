# Installation — EcoChallenge 2.0

Ce guide décrit l'installation locale du projet (backend + base MySQL + web admin + Android source).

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
  web/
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
- crée les 16 tables ;
- ajoute contraintes/index.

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
SERVER_PORT=8080
UPLOAD_DIR=uploads
CORS_ALLOWED_ORIGINS=http://localhost:5500,http://127.0.0.1:5500,http://localhost:3000,http://localhost:8081
```

### 4.2 Notes de configuration

- `DB_PASSWORD` : mot de passe MySQL local.
- `JWT_SECRET` : chaîne longue et aléatoire (>= 32 caractères).
- `UPLOAD_DIR` : dossier local des preuves (relatif au backend ou absolu).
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

## 6. Lancer le web admin

Depuis `web/` :

```bash
python -m http.server 5500
```

Ouvrir : `http://localhost:5500/login.html`.

Comptes de test :
- `admin@ecochallenge.local` / `Password123!`
- `moderator@ecochallenge.local` / `Password123!`

> Le web appelle l'API sur `http://localhost:8080` (voir `web/api.js`). Si le port/API change, adapter la config web.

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

### 401 sur endpoints protégés
- se reconnecter pour obtenir un JWT valide ;
- envoyer `Authorization: Bearer <token>`.

### Upload en échec
- vérifier que le champ multipart s'appelle `files` ;
- vérifier la taille (max 5MB/fichier, 20MB requête) ;
- vérifier que le dossier `UPLOAD_DIR` est inscriptible.

### Maven indisponible
Installer Maven ou utiliser une installation locale. Dans l'environnement de vérification, Maven a été utilisé localement ; sur un poste standard, préférer une installation standard et l'ajout au PATH.
