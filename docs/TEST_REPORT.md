# Rapport de tests — EcoChallenge 2.0

Date du rapport : 2026-12-20 (exécution locale sur la machine de développement).  
Périmètre : backend, base de données, API, web admin, build Android, vérification source.

## Résumé exécutif

| Domaine | Statut | Détail |
|---|---|---|
| Build backend Maven | **PASS (vérifié)** | Build Maven réussi (Maven installé localement / utilisé en local). |
| Tests backend automatisés | **PASS (vérifié)** | `mvn test` (profil `test`, DB `ecochallenge_test`) : **4 tests, 0 échec, 0 erreur, 0 ignoré**, `BUILD SUCCESS` (2026-12-20). |
| Schéma + données MySQL | **PASS (vérifié)** | `database/schema.sql` et `database/data.sql` chargés avec succès. |
| Flux API participant → modération | **PASS (vérifié)** | Register/login, soumission participation avec preuve, approbation modérateur, points attribués. |
| Idempotence approbation/points | **PASS (vérifié)** | Double approbation refusée (`400` / `BadRequestException` en test) ; aucune transaction de points dupliquée. |
| Notification après approbation/rejet | **PASS (vérifié)** | Notification créée pour l'utilisateur (approbation et rejet). |
| Classement mis à jour | **PASS (vérifié)** | Leaderboard reflète les points mis à jour. |
| Web admin (navigateur, étendu) | **PASS (vérifié)** | Login + dashboard + routes réelles + CRUD défis/catégories + modération approuvée en UI + filtre recherche. |
| Build Android debug | **PASS (vérifié)** | `gradle -p android assembleDebug` (Gradle 8.7, SDK temporaire) : **BUILD SUCCESSFUL**. APK généré. |
| Exécution Android émulateur/appareil | **NOT RUN** | Aucun lancement sur émulateur/appareil réalisé. |
| Push / PR GitHub via `gh` | **NOT RUN** | GitHub CLI (`gh`) non installé ; aucun dépôt Git/push réalisé dans l'espace de travail. |

## 1. Build backend

- **Action** : compilation/build Maven du backend.
- **Résultat** : **BUILD SUCCESS**.
- **Conclusion** : le projet backend compile.

## 2. Tests backend automatisés

- **Fichier** : `backend/src/test/java/com/ecochallenge/CoreServicesIntegrationTest.java`
- **Commande** : `mvn test` (profil `test`)
- **Contexte DB test** : `ecochallenge_test`, schéma/données chargés depuis `src/test/resources/schema.sql` et `src/test/resources/data.sql`.
- **Résultat (2026-12-20)** : `Tests run: 4, Failures: 0, Errors: 0, Skipped: 0` — **BUILD SUCCESS**.

### Couverture vérifiée
- Login modérateur retourne un JWT et le rôle `MODERATOR`.
- Filtres défis (`status`, `q`) retournent les résultats attendus.
- Flux modération transactionnel/idempotent :
  - soumission de participation avec `MockMultipartFile` (`files`),
  - approbation par modérateur,
  - points attribués une seule fois,
  - nouvelle approbation lève `BadRequestException`,
  - notification d'approbation créée.
- Rejet de participation : statut `REJECTED`, aucune attribution de points, notification de rejet créée.

### Note d'environnement
- PowerShell a pu retourner un code de sortie 1 uniquement parce qu'un avertissement JVM a été écrit sur stderr ; la sortie Maven indique bien `BUILD SUCCESS`. Ce n'est **pas** un échec de test.

## 3. Base de données

- **Action** : exécution de `database/schema.sql` puis `database/data.sql` sur MySQL local.
- **Résultat** : **PASS**.
- **Données seed confirmées** :
  - rôles : PARTICIPANT, MODERATOR, ADMIN ;
  - comptes : `admin@ecochallenge.local`, `moderator@ecochallenge.local`, `ali@ecochallenge.local`, `sara@ecochallenge.local`, `youssef@ecochallenge.local` (mot de passe seed : `Password123!`) ;
  - catégories, défis, participations, preuves seed, reviews, transactions de points, récompenses, équipes, favoris, notifications, audit.

## 4. Tests API (curl / intégration)

### 4.1 Flux vérifié

| Étape | Résultat | Observation |
|---|---|---|
| Login participant | PASS | JWT retourné. |
| Soumission participation avec preuve (multipart, champ `files`) | PASS | Participation créée en `PENDING`. |
| Login modérateur | PASS | JWT modérateur retourné. |
| Approbation participation | PASS | Participation passe à `APPROVED`, points attribués. |
| Double approbation (idempotence) | PASS | Deuxième appel retourne `400`, pas de double transaction. |
| Notification | PASS | Notification de type approbation créée. |
| Leaderboard | PASS | Classement mis à jour après approbation. |

### 4.2 Détails importants

- **Endpoint de soumission** : `POST /api/challenges/{id}/participations` (multipart).
- **Champs multipart** : `description` (texte), `files` (fichier, répétable).
- **Règle d'idempotence** : référence unique `PARTICIPATION:{id}:APPROVE` + mise à jour conditionnelle du statut `PENDING`.
- **Effet observé** : une seule attribution de points malgré répétition d'approbation.

## 5. Tests web admin (navigateur) — étendus

- **Contexte** : web servi via `python -m http.server 5500` ; backend sur `localhost:8080`.
- **Résultat global** : **PASS**.

### 5.1 Navigation / données réelles
Toutes les routes ont rendu des données réelles de l'API :
- Dashboard : 8 cartes de statistiques.
- Challenges : 5 lignes.
- Participations / modération : 7 lignes.
- Catégories : 5 lignes.
- Users : 5 lignes.
- Rewards : 3 lignes.
- Audit : 6 lignes.

### 5.2 Modération (action UI réelle)
- Un participant de test `webtest@ecochallenge.local` a été enregistré via API.
- Participation #8 soumise avec preuve PNG uploadée.
- L'admin a cliqué **Approuver** dans l'UI web avec commentaire.
- Résultat observé : ligne #8 passée à `APPROVED`, compteur pending passé de 2 à 1.
- Vérification DB : exactement 1 ligne de points `PARTICIPATION:8:APPROVE`, montant 50, total utilisateur 50.

### 5.3 CRUD défis (UI)
- Création "Défi test web" (#6) : OK.
- Édition en "Défi test web modifié" : OK.
- Suppression via boîte de confirmation : OK.
- Table revenue à 5 lignes.

### 5.4 CRUD catégories (UI)
- Création "Test Web" (#6) : OK.
- Suppression via boîte de confirmation : OK.
- Table revenue à 5 lignes.

### 5.5 Recherche / filtre
- Recherche "velo" : 1 résultat.
- Effacement du filtre : 5 résultats restaurés.

### 5.6 Correctif UI mineur
- Favicon SVG inline ajouté dans `web/index.html` pour supprimer le bruit console 404 favicon.

## 6. Android

### 6.1 Build (vérifié)
- **Action** : installation d'un SDK Android temporaire (non committé) sous `%LOCALAPPDATA%\Temp\opencode\android-sdk`.
- **Packages SDK installés** : `platforms;android-34`, `build-tools;34.0.0`, `platform-tools`.
- **Commande** : `gradle -p android assembleDebug` (Gradle 8.7).
- **Résultat** : **BUILD SUCCESSFUL**.
- **APK** : `android/app/build/outputs/apk/debug/app-debug.apk` (7 738 385 octets, 2026-12-20).

### 6.2 Corrections ayant permis le build
- Correction de caractères accentués corrompus dans XML/Kotlin Android.
- Correction d'un `android:layoutGravity` invalide.
- Ajout d'un fallback d'icône adaptive pour minSdk 24.
- Ajout d'un import manquant pour `ChallengeAdapter`.

### 6.3 Exécution device/émulateur
- **Résultat** : **NOT RUN**.
- **Raison** : aucun émulateur/appareil n'a été lancé dans cet environnement.
- **Statut** : la compilation et la génération d'APK sont vérifiées ; le comportement runtime Android sur appareil/émulateur reste à valider.

## 7. Outils / limitations d'environnement

| Élément | Statut |
|---|---|
| Maven | Disponible / utilisé |
| MySQL | Disponible / utilisé |
| Python | Utilisé pour servir `web/` |
| Navigateur/automation | Utilisé pour vérifier le web admin |
| SDK Android temporaire | Utilisé pour build (non committé) |
| Émulateur/appareil Android | Non lancé / NOT RUN |
| GitHub CLI (`gh`) | Non installé |
| Dépôt Git / push GitHub | Non initialisé / non effectué |

## 8. Anomalies / risques résiduels

- **Runtime Android non validé** : le build APK est OK, mais l'exécution sur émulateur/appareil reste à faire (risque résiduel d'UX/runtime/device).
- **Pas de CI** : les tests backend passent localement, mais aucune exécution CI automatisée n'est configurée/vérifiée.
- **Pas de dépôt GitHub publié** : aucun push/PR/issue effectué depuis cet environnement.
- **Réinitialisation mot de passe / email** : non implémentée (hors MVP actuel).
- **Pagination** : absente sur certaines listes, à surveiller avec volume.

## 9. Conclusion

Le cœur du MVP est **implémenté et vérifié** sur le périmètre testé : build backend, tests automatisés backend (4/4), base MySQL seedée, API d'authentification/participation/modération, idempotence des points, notifications, leaderboard, web admin validé en navigateur avec CRUD et modération réelle, et build Android debug produisant un APK. Les éléments non exécutés sont explicitement limités à l'exécution Android sur émulateur/appareil, à l'absence de CI et à l'absence de publication GitHub.
