# Tâches équipe — EcoChallenge 2.0

Répartition proposée pour 3 étudiants. Les tâches sont ordonnées pour limiter les conflits. Les statuts ci-dessous reflètent l'état local vérifié au 2026-12-20.

## Étudiant A — Backend / Base de données / Sécurité

### A1. Stabiliser la configuration d'environnement
- **Statut** : FAIT (vérifié)
- **Fichiers** : `backend/src/main/resources/application.yml`, `.env.example`, `docs/INSTALLATION.md`
- **Acceptance criteria** : backend démarre avec variables d'env; aucune donnée secrète commitée.
- **Tests** : build Maven, `GET /api/categories`.

### A2. Vérifier règles métier participations/points
- **Statut** : FAIT (vérifié)
- **Fichiers** : `backend/src/main/java/com/ecochallenge/service/ParticipationService.java`, `repository/PointRepository.java`, `repository/ParticipationRepository.java`
- **Acceptance criteria** : double approbation => 400/BadRequest, pas de double point.
- **Tests** : `CoreServicesIntegrationTest` + scénario curl du `docs/TEST_GUIDE.md`.

### A3. Compléter/valider endpoints manquants côté doc
- **Statut** : FAIT (doc présente)
- **Fichiers** : contrôleurs/repositories concernés, `docs/API_DOCUMENTATION.md`
- **Acceptance criteria** : doc correspond aux endpoints implémentés.
- **Tests** : requêtes curl par endpoint.

### A4. Nettoyage SQL/données démo
- **Statut** : FAIT (vérifié)
- **Fichiers** : `database/schema.sql`, `database/data.sql`
- **Acceptance criteria** : scripts s'exécutent sur base vide.
- **Tests** : exécuter schema + data puis requêtes de contrôle.

## Étudiant B — Web admin

### B1. Stabiliser login + session
- **Statut** : FAIT (vérifié navigateur)
- **Fichiers** : `web/login.html`, `web/app.js`, `web/api.js`
- **Acceptance criteria** : login admin OK, mauvais login affiche erreur.
- **Tests** : navigateur, compte admin seed.

### B2. Dashboard & modération
- **Statut** : FAIT (vérifié navigateur)
- **Fichiers** : `web/dashboard.html`, `web/moderation.html`, `web/app.js`, `web/styles.css`
- **Acceptance criteria** : approbation depuis UI met à jour la liste/statut.
- **Tests** : approbation participation #8 en UI, pending 2→1, DB point unique vérifié.

### B3. CRUD challenges/categories
- **Statut** : FAIT (vérifié navigateur)
- **Fichiers** : `web/challenges.html`, `web/categories.html`, `web/app.js`
- **Acceptance criteria** : CRUD fonctionne avec API réelle.
- **Tests** : créer/modifier/supprimer défi et catégorie en navigateur.

### B4. Polish démo
- **Statut** : FAIT (vérifié de base)
- **Fichiers** : `web/styles.css`, `web/*.html`, `docs/DEMO_GUIDE.md`
- **Acceptance criteria** : parcours démo sans blocage visible.
- **Tests** : run-through navigateur complet.

## Étudiant C — Android

### C1. Configurer build Android
- **Statut** : FAIT (build local vérifié) / device NON TESTÉ
- **Fichiers** : `android/build.gradle.kts`, `android/settings.gradle.kts`, `android/gradle.properties`, `android/app/build.gradle.kts`
- **Acceptance criteria** : Gradle sync + build debug réussissent.
- **Tests réalisés** : `gradle -p android assembleDebug` (Gradle 8.7, SDK temporaire) → **BUILD SUCCESSFUL**. APK : `android/app/build/outputs/apk/debug/app-debug.apk` (7 738 385 octets).
- **Reste à faire** : valider le build/sync sur le poste étudiant Android Studio (SDK installé normalement).

### C2. Câbler API base URL + auth
- **Statut** : IMPLÉMENTÉ (source) / runtime device NON TESTÉ
- **Fichiers** : `android/.../network/*`, `android/.../storage/*`, `android/.../ui/*Auth*`
- **Acceptance criteria** : login OK, token persisté, routes protégées appelées avec Bearer.
- **Tests à faire** : émulateur/appareil + backend local.

### C3. Flux défis + soumission preuve
- **Statut** : IMPLÉMENTÉ (source) / runtime device NON TESTÉ
- **Fichiers** : `android/.../ui/*Challenge*`, `android/.../network/*`, `android/.../model/*`
- **Acceptance criteria** : participation créée en PENDING visible côté web/admin.
- **Tests à faire** : soumission depuis émulateur/appareil puis vérification modération web.

### C4. Écrans progression/équipe/notifications
- **Statut** : IMPLÉMENTÉ (source) / runtime device NON TESTÉ
- **Fichiers** : `android/.../ui/*Leaderboard*`, `*Teams*`, `*Notifications*`, `*Home*`
- **Acceptance criteria** : écrans chargent sans crash, données cohérentes avec API.
- **Tests à faire** : navigation manuelle complète sur émulateur/appareil.

## Tâches transverses

### T1. Démo end-to-end
- **Statut** : PARTIEL (backend/web vérifiés, Android device non exécuté)
- **Owners** : A + B + C
- **Fichiers** : `docs/DEMO_GUIDE.md`, `docs/TEST_REPORT.md`
- **Acceptance criteria** : scénario complet exécuté une fois de bout en bout.
- **Note** : flux API + web vérifiés le 2026-12-20 ; exécution Android sur device/émulateur reste à faire.

### T2. Préparation livraison
- **Statut** : FAIT (docs locales) / publication GitHub BLOQUÉE
- **Owners** : A
- **Fichiers** : `README.md`, `docs/*`
- **Acceptance criteria** : instructions install/run/test cohérentes.
- **Note** : pas de push/PR/issue GitHub (gh absent, repo non initialisé).
