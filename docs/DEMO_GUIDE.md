# Guide de démonstration — EcoChallenge 2.0

## Objectif de la démo

Montrer un flux complet et crédible : **connexion → consultation défi → soumission preuve → modération → attribution de points → mise à jour classement/dashboard**.

Durée recommandée : 8–12 minutes.

## Préparation (avant la démo)

1. Base initialisée :
   ```bash
   mysql -u root -p < database/schema.sql
   mysql -u root -p < database/data.sql
   ```
2. Backend lancé (`http://localhost:8080`).
3. Web admin lancé (`http://localhost:5500/login.html`).
4. (Optionnel) Android Studio/émulateur prêt si démonstration mobile. **Un APK debug a déjà été compilé localement** (`android/app/build/outputs/apk/debug/app-debug.apk`) ; l'exécution sur émulateur/appareil reste une étape de vérification optionnelle.
5. Avoir un petit fichier image `preuve.jpg` pour l'upload.

## Comptes démo

Mot de passe pour tous les comptes seed : `Password123!`

| Rôle | Email | Usage |
|---|---|---|
| Admin | `admin@ecochallenge.local` | dashboard, CRUD |
| Modérateur | `moderator@ecochallenge.local` | approbation/rejet |
| Participant | `ali@ecochallenge.local` | soumission preuve |
| Participant | `sara@ecochallenge.local` | consultation classement |
| Participant | `youssef@ecochallenge.local` | exemple historique |

## Script de démo

### 1) Connexion admin (web)
- Ouvrir `http://localhost:5500/login.html`.
- Se connecter avec `admin@ecochallenge.local` / `Password123!`.
- **Attendu** : accès au dashboard, statistiques réelles (utilisateurs, défis, participations, points).

### 2) Montrer les défis existants
- Aller sur la page Challenges.
- Montrer les défis seed (Tri sélectif, Vélo, Sac réutilisable, etc.).
- **Attendu** : liste chargée depuis l'API.

### 3) Soumettre une participation (API ou Android)

#### Option A — curl (fiable en démo)
```bash
# login participant
curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"ali@ecochallenge.local","password":"Password123!"}'
```

Puis soumettre (remplacer TOKEN) :

```bash
curl -s -X POST http://localhost:8080/api/challenges/4/participations \
  -H "Authorization: Bearer TOKEN" \
  -F "description=Preuve démo: multiprise éteinte pendant une semaine" \
  -F "files=@./preuve.jpg"
```

- **Attendu** : JSON avec `status":"PENDING"`, `pointsAwarded":0`, média présent.

#### Option B — Android (optionnel, si émulateur/appareil prêt)
- **Pré-requis** : APK debug déjà compilé localement (`android/app/build/outputs/apk/debug/app-debug.apk`, build vérifié le 2026-12-20). L'exécution sur émulateur/appareil n'a pas été validée dans cet environnement et reste une vérification optionnelle.
- Installer/lancer l'APK sur émulateur (API `10.0.2.2:8080`) ou appareil physique (IP LAN du PC).
- Login avec Ali.
- Ouvrir un défi actif.
- Ajouter description + photo.
- Envoyer.
- **Attendu** : message de succès / participation en attente.

### 4) Modération
- Dans le web admin (admin ou modérateur), ouvrir Modération.
- Montrer la participation en attente.
- Approuver avec commentaire : "Preuve claire".
- **Attendu** : statut passe à `APPROVED`.

### 5) Vérifier l'effet métier

#### Points / profil
```bash
curl -s http://localhost:8080/api/users/me -H "Authorization: Bearer TOKEN_ALI"
```
- **Attendu** : `totalPoints` augmenté (une seule fois).

#### Notification
```bash
curl -s http://localhost:8080/api/notifications -H "Authorization: Bearer TOKEN_ALI"
```
- **Attendu** : notification `PARTICIPATION_APPROVED`.

#### Leaderboard
```bash
curl -s "http://localhost:8080/api/leaderboard?period=all"
```
- **Attendu** : participant approuvé avec le nouveau total.

### 6) Montrer la robustesse (idempotence)
- Rejouer l'appel d'approbation sur la même participation.
- **Attendu** : erreur `400` "Participation is not pending" (ou équivalent), pas de double attribution.

Message à dire à l'oral : *"L'approbation est transactionnelle et idempotente : une référence unique de transaction de points empêche le double crédit."*

### 7) Optionnel : rejet
- Soumettre une autre participation.
- La rejeter avec motif.
- **Attendu** : statut `REJECTED`, notification avec motif.

## Plan B (si un élément échoue)

- **Web en panne** : démontrer via curl + dashboard JSON (`/api/admin/dashboard`).
- **Upload Android non prêt / pas d'émulateur** : utiliser curl multipart (même endpoint). Le build APK est déjà vérifié ; seul le runtime device manque.
- **MySQL sale** : réexécuter `schema.sql` + `data.sql`.
- **Token expiré** : relogin.

## Points à mettre en avant

- Même API consommée par web et Android.
- Rôles et sécurité JWT.
- Preuve uploadée (multipart `files`).
- Modération métier.
- Idempotence points (point fort technique).
- Tests backend automatisés 4/4 PASS + web admin vérifié en navigateur + APK Android debug compilé.
- Données seed pour démo reproductible.
