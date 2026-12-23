# Rapport de tests et matrice R08–R16 — EcoChallenge 2.0

Date : 2026-12-23. Branche : `feature/backend`. Périmètre : `backend/`, `database/`, `docs/`, `README.md`, `.github/`. Aucune modification de `android/` ni `web/`, aucun commit ni push.

## 1. Résumé exécutif

| Vérification | Statut | Preuve |
|---|---|---|
| Branche de travail | **PASS** | `git branch --show-current` → `feature/backend` |
| `git diff --check` | **PASS** | Aucune erreur de whitespace |
| Java / Maven | **PASS** | JDK 17.0.12, Maven 3.10.3, Spring Boot 3.3.5 |
| `mvn -B clean test` | **PASS** | **Tests run: 56, Failures: 0, Errors: 0, Skipped: 0**, `BUILD SUCCESS` |
| Migrations Flyway isolées | **PASS** | `ecochallenge_flyway_test` : versions `1..7`, 24 tables + vue `user_rewards` |
| Concurrence MySQL réelle | **PASS** | `ConcurrencyIntegrationTest` (3 tests, threads + lignes MySQL vérifiées) |
| Sécurité fichiers / jetons | **PASS** | `FileSecurityIntegrationTest` (4), `SecurityTokensIntegrationTest` (7), `HttpSecurityIntegrationTest` (9) |
| CI GitHub Actions | **AJOUTÉE** | `.github/workflows/backend-ci.yml` (JDK 17, MySQL 8.4, `mvn clean test`, contrôle Flyway) |
| Android / Web inchangés | **PASS** | `git status` : aucun fichier sous `android/` ni `web/` |
| Commit / push | **NON EFFECTUÉ** | `main` intact |

> Note d'environnement : PowerShell peut afficher `Exit code: 1` à cause d'un avertissement JVM écrit sur stderr (`Sharing is only supported for boot loader classes...`). La sortie Maven indique explicitement `BUILD SUCCESS` et `Failures: 0, Errors: 0`.

## 2. Commandes de validation

```powershell
# Depuis la racine du projet
git branch --show-current
git diff --check

# Depuis backend/
& 'C:\Program Files\apache-maven-3.10.3\bin\mvn.cmd' -B clean test
```

Bases MySQL isolées utilisées (aucune base de production/démo modifiée) :
- `ecochallenge_test` : schéma + données rechargés à chaque contexte via `test-schema.sql` / `test-data.sql` ;
- `ecochallenge_flyway_test` : migrations `V1`→`V7` appliquées par `FlywayIsolatedIntegrationTest`.

## 3. Détail des 56 tests

| Classe | Tests | Lot | Couverture |
|---|---:|---|---|
| `ApiV1CompatibilityIntegrationTest` | 4 | F | Alias `/api/v1/**` vs `/api/**`, auth, catalogues publics, domaines authentifiés, contrôles d'accès, absence de routes fictives |
| `ConcurrencyIntegrationTest` | 3 | G | Double approbation, double échange `stock=1`, double attribution XP ; vérification des lignes MySQL |
| `CoreServicesIntegrationTest` | 5 | A | login JWT/rôles, filtres défis, magic bytes, approbation idempotente, rejet sans points |
| `FileSecurityIntegrationTest` | 4 | G | 5 Mo exact / +1 octet, JPEG/PNG/GIF/WEBP/PDF, faux fichiers et MIME spoofé, nom aléatoire, traversal, upload HTTP, accès tiers, compte désactivé, `nosniff` + `attachment` |
| `FlywayIsolatedIntegrationTest` | 1 | B, D, I | versions `1..7`, tables attendues, vue `user_rewards`, `uq_team_members_user`, 3 facteurs |
| `GamificationRulesIntegrationTest` | 3 | D / R08 | seuils niveaux 2→5 (100/300/600/1000 XP), rupture de streak, badges idempotents |
| `HttpSecurityIntegrationTest` | 9 | A, C | 401/403 JSON, rôles, ownership, changement mot de passe, média `nosniff`, `/api/me/**` |
| `ImpactReproducibilityIntegrationTest` | 1 | B / R10 | historique figé par snapshot, non affecté par une nouvelle version du facteur |
| `LeaderboardPaginationIntegrationTest` | 2 | E / R11, R14 | pagination `all|week|month` utilisateurs/équipes, whitelist de tri, filtres conservés |
| `Lot3FeaturesIntegrationTest` | 6 | A | historique/ajustement points, échange récompense, mot de passe, rôles, XP/série/badges, impact documenté |
| `MissionsIntegrationTest` | 3 | D / R09 | progression calculée serveur, récompenses idempotentes, catégorie Eau, endpoints |
| `P2ExtensionsIntegrationTest` | 4 | I | saisons/classement calculé, préférences + consentement sans push fictif, invitations d'équipe, galerie médias |
| `RateLimitUnitTest` | 1 | C | fenêtre et dépassement 429 |
| `SecurityTokensIntegrationTest` | 7 | C / R13 | rotation refresh + révocation famille, expiration, tampering, logout, reset password à usage unique, compte désactivé |
| `SecurityUnitTest` | 3 | C | `JWT_SECRET` absent/vide/court refusé, round-trip et falsification, expiration |

Total : **56 tests, 0 échec, 0 erreur, 0 ignoré**.

## 4. Migrations Flyway V1 → V7

| Version | Périmètre | Caractère |
|---|---|---|
| `V1__baseline_schema.sql` | 16 tables initiales, `uq_team_members_user` | Non destructif (`CREATE TABLE IF NOT EXISTS`) |
| `V2__integrity_constraints.sql` | contraintes `CHECK` | Non destructif |
| `V3__gamification_impact.sql` | 9 tables gamification/impact, 3 facteurs à `factor_value=NULL` | Non destructif |
| `V4__impact_reproducibility.sql` | colonnes snapshot `user_impact` + backfill depuis `impact_factors` | Non destructif |
| `V5__security_tokens.sql` | `user_token_versions`, `refresh_tokens`, `revoked_access_tokens`, `password_reset_tokens` | Non destructif |
| `V6__missions.sql` | `missions`, `mission_progress` | Non destructif |
| `V7__p2_extensions.sql` | `RENAME user_rewards → reward_redemptions` + vue `user_rewards`, `user_notification_preferences`, `team_invitations`, `challenge_media`, `seasons`, `season_rankings` | Non destructif pour les données (rename + vue) |

V1/V2/V3 n'ont pas été modifiés. `FLYWAY_ENABLED=false` par défaut ; sauvegarde obligatoire avant activation sur une base existante.

## 5. Matrice R08–R16 (cahier §11.1)

| ID | Exigence backend | État | Implémentation / preuve |
|---|---|---|---|
| **R08** | XP, niveaux et badges : règles serveur | **COUVERT** | `GamificationService` + `GamificationRepository` (`user_xp_transactions` à référence unique, `user_levels`, `user_badges`) ; `GamificationRulesIntegrationTest` (niveaux 2–5, badges idempotents) ; points et XP séparés |
| **R09** | Missions et streaks : progression calculée | **COUVERT** | `V6__missions.sql`, `MissionService`/`MissionRepository` (progression depuis tables de vérité, plafonnée à `target_value`), `markCompleted` atomique + références `MISSION:*` ; `MissionsIntegrationTest`, `GamificationRulesIntegrationTest` (rupture streak) |
| **R10** | Impact écologique versionné et explicable | **COUVERT** | `V4` snapshot complet dans `user_impact` (`factor_value`, `factor_version`, `factor_source`, libellé, unité), backfill non destructif ; `ImpactReproducibilityIntegrationTest` ; aucun chiffre inventé |
| **R11** | Équipes et classements par période | **COUVERT** | `TeamRepository.teamLeaderboardQuery(period)` et `PointRepository.leaderboardQuery(period)` sur `point_transactions` (`all|week|month`) ; `LeaderboardPaginationIntegrationTest` ; invitations d'équipe `V7` + `TeamInvitationService` |
| **R12** | Notifications push : consentement et scénarios | **PRÉREQUIS SEUL** | `user_notification_preferences` + `NotificationPreferenceService` (`push_consent_at`, `push_delivery_enabled=false`) ; `P2ExtensionsIntegrationTest`. **Livraison push non implémentée** conformément à §14.2 (« phase ultérieure ») : décision à confirmer par l'équipe, aucun envoi fictif |
| **R13** | Refresh/revocation JWT et reset password | **COUVERT** | `V5`, `TokenService`, `JwtUtil` (`tv`, `jti`), `AuthController`/`AuthService`, horloge MySQL, rate limiting 429 ; `SecurityTokensIntegrationTest` (7 tests), `RateLimitUnitTest` |
| **R14** | Pagination et filtres avancés | **COUVERT** | `PaginationUtil` (whitelist de tri, `content/page/size/totalElements/totalPages/sort`) sur `/api/v1/**` + opt-in `/api/**`, filtres conservés ; `LeaderboardPaginationIntegrationTest`, `ApiV1CompatibilityIntegrationTest` |
| **R15** | CI GitHub Actions | **COUVERT (backend)** | `.github/workflows/backend-ci.yml` : JDK 17, service MySQL 8.4, `mvn -B clean test`, vérification Flyway. Jobs Android/Web non ajoutés hors périmètre |
| **R16** | Tests complets et documentation | **COUVERT (backend)** | 56 tests PASS, `docs/TEST_REPORT.md`, `docs/API_DOCUMENTATION.md`, `docs/ARCHITECTURE.md`, `docs/INSTALLATION.md`, `README.md` mis à jour |

## 6. Validation concurrence et sécurité fichiers (LOT G)

- **Double approbation** : 2 threads appelant `approve()` → exactement 1 `APPROVED`, 1 `participation_reviews`, 1 `PARTICIPATION:{id}:APPROVE`, 1 `XP:{id}:APPROVE`, 1 notification, solde et XP crédités une seule fois.
- **Double échange stock=1** : 2 threads appelant `redeem()` → 1 succès, 1 `BadRequestException`, `stock=0`, 1 ligne `reward_redemptions`, 1 `SPEND`, jamais de solde négatif.
- **Double XP** : 2 threads avec la même référence → 1 insertion `user_xp_transactions`, 1 seule attribution.
- **Fichiers** : 5 Mo exact accepté / 5 Mo + 1 octet refusé ; les 5 types autorisés détectés par magic bytes (extension jamais fiable) ; `<html>` déguisé en `.jpg` et MIME spoofé refusés ; nom stocké `[0-9a-f]{32}.<ext>` ; `../../evil/...` neutralisé ; traversal en lecture → 404 ; accès tiers → 403 ; compte désactivé → 401 ; `Content-Type` détecté + `X-Content-Type-Options: nosniff` + `Content-Disposition: attachment`.

## 7. Résultats historiques (sessions précédentes, non réexécutés ici)

| Élément | Statut historique |
|---|---|
| Web admin en navigateur (login, dashboard, CRUD, modération) | PASS (2026-12-20) |
| Build Android debug `gradle -p android assembleDebug` → APK 7 738 385 octets | PASS (2026-12-20) |
| Exécution Android émulateur/appareil | NOT RUN |

## 8. Risques résiduels / décisions à confirmer

- **Activation Flyway sur base existante** : sauvegarde obligatoire ; `baseline-on-migrate=true`, `baseline-version=1`. `V7` renomme `user_rewards` en `reward_redemptions` et crée une vue de compatibilité : vérifier qu'aucun processus externe n'écrit dans `user_rewards` avant migration.
- **Documentation des facteurs d'impact** : tant que `source = NOT_DOCUMENTED`, aucun indicateur chiffré n'est produit.
- **Notifications push (R12)** : uniquement prérequis (préférences et consentement) ; la stratégie de livraison doit être validée par l'équipe (§14.2).
- **Livraison email reset** : `logging` par défaut ; un service SMTP réel reste à configurer en production.
- **Adaptation Android/Web** : `/uploads/**` remplacé par l'endpoint média authentifié ; `/api/v1/**` disponible en parallèle de `/api/**`. Ces dossiers n'ont pas été modifiés.
- **Publication GitHub** : aucun commit, push, PR ni issue réalisé depuis cet environnement.

## 9. Mise à jour du 23/12/2026 : Android, administration web et site public

Cette section complète les précédentes, qui décrivent le seul lot backend.

| Vérification | Statut |
|---|---|
| Suite backend `mvn test` | **71 tests, 0 échec, 0 erreur** |
| Migrations `V1`→`V9` sur base vierge et sur base existante | PASS |
| Installation neuve `schema.sql` puis `data.sql` | PASS |
| Build Android debug, tests unitaires (13) et lint | PASS, sans erreur |
| Administration dans Chromium avec le vrai backend : connexion, modération, défis, impact, médias, catégories, récompenses, utilisateurs, équipes, notifications, paramètres, audit, rôle modérateur, serveur coupé, session expirée | PASS |
| Site public dans Chromium avec le vrai backend : toutes les pages, contact, inscription, espace personnel | PASS |
| Affichage à 1440, 820 et 390 pixels, thèmes sombre et clair | PASS |

Non vérifié : autres navigateurs que Chromium, lecteurs d'écran, hébergement HTTPS.
