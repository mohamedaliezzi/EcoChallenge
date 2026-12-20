# Guide de test — EcoChallenge 2.0

Ce guide décrit comment vérifier le projet localement (tests manuels, curl, navigateur). Il ne suppose pas de secrets en clair dans le dépôt : utiliser les variables d'environnement / `.env` local.

## 1. Préconditions

- MySQL démarré, base initialisée :
  ```bash
  mysql -u root -p < database/schema.sql
  mysql -u root -p < database/data.sql
  ```
- Backend lancé sur `http://localhost:8080`.
- Web admin servi sur `http://localhost:5500` (pour tests navigateur).
- Outil `curl` disponible (PowerShell : `curl.exe` recommandé pour éviter l'alias `Invoke-WebRequest`).

Comptes seed (mot de passe : `Password123!`) :
- Admin : `admin@ecochallenge.local`
- Modérateur : `moderator@ecochallenge.local`
- Participant : `ali@ecochallenge.local`

## 2. Tests backend automatisés (JUnit / Maven)

Tests ajoutés : `backend/src/test/java/com/ecochallenge/CoreServicesIntegrationTest.java`.

Commande (depuis `backend/`) :

```bash
mvn test
```

Notes :
- Le profil `test` utilise la base `ecochallenge_test` et charge `src/test/resources/schema.sql` + `src/test/resources/data.sql`.
- Résultat vérifié le 2026-12-20 : **`Tests run: 4, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`**.
- Les tests couvrent : login JWT + rôle MODERATOR, filtres défis, approbation transactionnelle/idempotente (soumission avec `MockMultipartFile`, approbation, points attribués une seule fois, seconde approbation => `BadRequestException`, notification créée), rejet crée notification sans points.
- Note PowerShell : un warning JVM sur stderr peut faire apparaître un code de sortie PowerShell non nul ; se fier à la ligne Maven `BUILD SUCCESS`.

## 3. Smoke tests API

### 3.1 Catégories publiques
```bash
curl http://localhost:8080/api/categories
```
**Attendu** : `200`, tableau JSON de catégories.

### 3.2 Défis publics
```bash
curl "http://localhost:8080/api/challenges?status=ACTIVE"
```
**Attendu** : `200`, liste de défis actifs.

### 3.3 Login
```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"ali@ecochallenge.local","password":"Password123!"}'
```
**Attendu** : `200`, JSON contenant `token`, `type` = `Bearer`, `user.roles` incluant `PARTICIPANT`.

## 4. Flux complet (participant → modération → points)

Ce flux correspond au scénario vérifié pendant l'intégration.

### Étape A — Login participant
```bash
curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"ali@ecochallenge.local","password":"Password123!"}'
```
Conserver `token` participant (`$ALI_TOKEN`).

### Étape B — Vérifier le profil / points initiaux
```bash
curl -s http://localhost:8080/api/users/me \
  -H "Authorization: Bearer $ALI_TOKEN"
```
**Attendu** : profil Ali, `totalPoints` visible.

### Étape C — Soumettre une participation avec preuve (multipart)
> Le nom du champ fichier est **`files`**. Le champ texte est **`description`**.

```bash
curl -s -X POST http://localhost:8080/api/challenges/4/participations \
  -H "Authorization: Bearer $ALI_TOKEN" \
  -F "description=Preuve de test: appareils en veille eteints" \
  -F "files=@./preuve.jpg"
```
**Attendu** : `200`, participation avec `status` = `PENDING`, `pointsAwarded` = 0, `media[]` non vide.

**Cas d'erreur à vérifier** :
- resoumission même challenge/utilisateur : `400` "You already participated in this challenge".
- challenge inactif : `400`.
- sans token : `401`.

### Étape D — Login modérateur
```bash
curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"moderator@ecochallenge.local","password":"Password123!"}'
```
Conserver `$MOD_TOKEN`.

### Étape E — Lister les participations en attente
```bash
curl -s http://localhost:8080/api/admin/participations/pending \
  -H "Authorization: Bearer $MOD_TOKEN"
```
**Attendu** : `200`, liste contenant la participation soumise.

### Étape F — Approuver la participation
```bash
curl -s -X POST http://localhost:8080/api/admin/participations/{id}/approve \
  -H "Authorization: Bearer $MOD_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"comment":"Preuve valide"}'
```
**Attendu** : `200`, participation `APPROVED`, `pointsAwarded` = points du défi.

### Étape G — Vérifier l'idempotence (double approbation)
Répéter la même requête d'approbation.
**Attendu** : `400` (participation non en attente). Aucune seconde transaction de points ne doit être créée.

Vérification SQL optionnelle :
```sql
SELECT reference, COUNT(*) FROM point_transactions GROUP BY reference HAVING COUNT(*) > 1;
```
**Attendu** : aucun doublon.

### Étape H — Vérifier les points utilisateur
```bash
curl -s http://localhost:8080/api/users/me -H "Authorization: Bearer $ALI_TOKEN"
```
**Attendu** : `totalPoints` augmenté d'une seule fois.

### Étape I — Vérifier notification
```bash
curl -s http://localhost:8080/api/notifications -H "Authorization: Bearer $ALI_TOKEN"
```
**Attendu** : notification `PARTICIPATION_APPROVED` contenant le nom du défi et les points.

### Étape J — Vérifier leaderboard
```bash
curl -s "http://localhost:8080/api/leaderboard?period=all"
```
**Attendu** : utilisateur approuvé avec le total mis à jour.

## 5. Tests web admin (navigateur)

1. Ouvrir `http://localhost:5500/login.html`.
2. Se connecter avec `admin@ecochallenge.local` / `Password123!`.
3. **Attendu** : redirection dashboard, données réelles affichées.
4. Vérifier les routes : dashboard, challenges, participations/modération, categories, users, rewards, audit.
5. Ouvrir Modération : approuver/rejeter une participation en attente.
6. Ouvrir Challenges : créer/modifier/supprimer un défi.
7. Ouvrir Categories : créer/supprimer une catégorie.
8. Tester recherche/filtre défis (ex. "velo").
9. Se déconnecter puis tester un mauvais mot de passe.

Scénario navigateur vérifié le 2026-12-20 : toutes les routes ont rendu des données API réelles (dashboard 8 cartes, challenges 5, participations 7, catégories 5, users 5, rewards 3, audit 6) ; modération approuvée en UI (participation #8) ; CRUD défi/catégorie et filtre "velo" validés.

## 6. Build Android (vérifié) / exécution device (à faire)

Build DEBUG vérifié localement (2026-12-20) :

```bash
gradle -p android assembleDebug
```

- Résultat : **BUILD SUCCESSFUL** (Gradle 8.7, SDK temporaire sous `%LOCALAPPDATA%\Temp\opencode\android-sdk`, non committé).
- APK : `android/app/build/outputs/apk/debug/app-debug.apk` (7 738 385 octets).
- **Non exécuté** : lancement sur émulateur/appareil (à réaliser sur un poste avec Android Studio/SDK + AVD ou téléphone).

Checklist device/émulateur à faire par l'étudiant :
- Lancer backend accessible depuis émulateur (`10.0.2.2:8080`).
- Login avec compte seed.
- Liste des défis chargée.
- Détail défi + envoi participation avec image (champ `files`).
- Consultation participations/notifications/classement/équipes.
- Déconnexion.

## 7. Tests de régression recommandés

- Register nouveau participant puis login.
- Accès admin refusé avec token participant (`403/401` selon route).
- Création catégorie doublon / suppression catégorie utilisée.
- Rejoindre équipe puis tentative de rejoindre une seconde équipe (doit échouer).
- Marquer notification comme lue (`PATCH /api/notifications/{id}/read`).
- Filtres challenges : `status`, `categoryId`, `difficulty`, `q`.

## 8. Build backend (Maven)

```bash
cd backend
mvn clean test
mvn clean package
```

**Note environnement vérifié** : Maven a été utilisé localement pour valider le build/tests. Sur un poste standard, installer Maven et l'ajouter au PATH.
