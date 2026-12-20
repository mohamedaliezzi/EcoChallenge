# Handoff équipe — EcoChallenge 2.0

## Objectif

Permettre à une équipe de 3 étudiants de finaliser, stabiliser et démontrer EcoChallenge 2.0 sans conflits de fichiers. Le MVP technique est implémenté et largement vérifié (backend/API/tests/web/Android build) ; le travail restant est surtout : exécution Android sur device/émulateur, packaging démo, et publication Git sur une machine équipée.

## Répartition (3 personnes)

| Étudiant | Rôle principal | Périmètre |
|---|---|---|
| Étudiant A | Backend / DB / sécurité | API Spring Boot, SQL, règles métier, tests API |
| Étudiant B | Web admin / UX démo | `web/`, intégration API, scénarios de modération/dashboard |
| Étudiant C | Android / intégration mobile | `android/`, Retrofit, écrans participant, tests device/émulateur |

## Règles anti-conflit

- **Un seul owner par fichier** à la fois. Si un changement transverse est nécessaire, créer une petite PR/commit dédié.
- Ne pas reformater tout le projet.
- Contrats API : toute modification d'endpoint/JSON doit être annoncée dans `docs/API_DOCUMENTATION.md` avant merge.
- Ne jamais committer `.env` ni secrets.
- Préférer des branches :
  - `feat/backend-*`
  - `feat/web-*`
  - `feat/android-*`
  - `docs/*`

## Dépendances entre membres

```mermaid
flowchart LR
  A[Étudiant A\nBackend/DB] -->|contrat API stable| B[Étudiant B\nWeb]
  A -->|contrat API stable| C[Étudiant C\nAndroid]
  B -->|feedback UX / bugs API| A
  C -->|feedback runtime device / DTO/upload/auth| A
  B --> D[Démo finale]
  C --> D
  A --> D
```

## Livrables attendus par membre

### Étudiant A (Backend/DB)
- Backend démarre proprement avec `.env`.
- Endpoints MVP stables et documentés.
- Scripts SQL validés.
- Tests backend automatisés maintenus au vert (`mvn test`).

### Étudiant B (Web admin)
- Login/dashboard/modération/challenges fonctionnels.
- Gestion erreurs API visible (401/400).
- Démo web fluide (CRUD + modération déjà vérifiés).

### Étudiant C (Android)
- Build Android déjà vérifié localement (APK debug généré) ; conserver la compilabilité.
- Tester l'APK sur émulateur/appareil : login, liste défis, détail, soumission preuve, notifications/leaderboard.
- URL API configurable (émulateur/appareil).

## Definition of Done (global)

- [x] `schema.sql` + `data.sql` exécutés sur base propre.
- [x] Backend build OK (`mvn clean package` / build Maven).
- [x] Tests backend automatisés PASS (4/4).
- [x] Login web + dashboard + CRUD/modération vérifiés en navigateur.
- [x] Flux participant→modération→points vérifié par API/tests.
- [x] Android buildé (APK debug) sur environnement local.
- [ ] Android testé sur émulateur/appareil (à faire par Étudiant C).
- [x] Docs mises à jour.
- [x] Aucun secret dans le repo.
- [ ] Publication GitHub (repo/PR/issues) — non faite (gh absent).

## Points sensibles à ne pas casser

- Nom du champ multipart : `files` (et `description`).
- Référence idempotente `PARTICIPATION:{id}:APPROVE`.
- Règle : une participation par utilisateur/challenge.
- Règles CORS / URL API.
- Enum statuts : `PENDING/APPROVED/REJECTED`, défis `ACTIVE/...`.

## Checklist de handoff

- Vérifier `application.yml` et `.env.example`.
- Vérifier que `uploads/` est ignoré/traité correctement.
- Lancer le scénario de `docs/DEMO_GUIDE.md`.
- Capturer preuves (captures/notes) pour le rapport final, y compris test device Android.
