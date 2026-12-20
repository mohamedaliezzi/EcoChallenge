# Décisions techniques — EcoChallenge 2.0

Ce document justifie les principaux choix techniques du projet, en tenant compte du contexte académique (équipe de 3, délai court), des objectifs produit (MVP fiable, démontrable) et des contraintes d'environnement.

## 1. Backend : Spring Boot 3.3.5 + Java 17

**Décision** : utiliser Spring Boot 3.3.5 avec Java 17.

**Raisons** :
- Stack mature, bien documentée, adaptée aux API REST sécurisées.
- Java 17 est une base LTS stable, compatible avec l'écosystème Spring Boot 3.
- Démarrage rapide d'un projet structuré (Web, Security, Validation, JDBC).
- Intégration naturelle avec MySQL et Maven.

**Compromis** : framework plus verbeux qu'une stack minimaliste, mais gain en robustesse et en clarté pour un projet évalué.

## 2. Accès données : JDBC / JdbcTemplate (pas JPA)

**Décision** : utiliser `spring-boot-starter-jdbc` et `JdbcTemplate`, sans JPA/Hibernate.

**Raisons** :
- Contrôle explicite du SQL (important pour les règles métier sensibles : approbation, points, classements).
- Moins de "magie" ORM : comportement plus prévisible pour une équipe étudiante.
- Facilite la mise en place de requêtes d'agrégation (dashboard, leaderboard) et de mises à jour conditionnelles.
- Schéma SQL maîtrisé directement (`schema.sql`), cohérent avec le cahier des charges base de données.

**Compromis** :
- Plus de code de mapping manuel.
- Pas de génération automatique de schéma/migrations ORM.

**Mitigation** : repositories dédiés, DTO/mapper simples, scripts SQL versionnés.

## 3. Authentification : JWT stateless + BCrypt

**Décision** : JWT Bearer (jjwt) avec session stateless Spring Security ; mots de passe hashés BCrypt.

**Raisons** :
- **Stateless** : adapté aux clients multiples (web + Android) sans session serveur.
- **JWT** : simple à transporter dans `Authorization: Bearer <token>`.
- **BCrypt** : hash robuste avec sel, standard pour les mots de passe.
- Rôles (`PARTICIPANT`, `MODERATOR`, `ADMIN`) portés par l'utilisateur en base et appliqués par Spring Security.

**Compromis** :
- Révocation de token non implémentée (pas de blacklist/refresh token).
- Le secret JWT doit être géré proprement par environnement.

**Mitigation** : secret/expiration configurables par variables d'environnement (`JWT_SECRET`, `JWT_EXPIRATION_MS`), durée par défaut 24h.

## 4. Attribution des points : idempotence transactionnelle

**Décision** : rendre l'approbation idempotente et sûre via transaction + contrainte unique.

**Mécanisme implémenté** :
- `@Transactional` sur l'approbation.
- Mise à jour conditionnelle de la participation : seulement si statut `PENDING`.
- Insertion de transaction de points avec référence unique `PARTICIPATION:{id}:APPROVE` (`INSERT IGNORE` / contrainte unique).
- Incrément du `total_points` utilisateur uniquement si l'insertion de transaction a réellement eu lieu.
- Création de notification + audit + review.

**Raisons** :
- Empêcher le double crédit de points en cas de double clic, retry réseau ou appel répété.
- Garantir la traçabilité (table `point_transactions`).
- Conserver une logique métier explicable et testable.

**Preuve** : test curl et test automatisé JUnit vérifiés — une seconde approbation est refusée (`400` / `BadRequestException`) et n'ajoute pas de doublon de points.

## 5. Stockage des preuves : système de fichiers local

**Décision** : stocker les fichiers uploadés localement (`UPLOAD_DIR`, défaut `uploads/`) via `FileStorageService`.

**Raisons** :
- Simple à démontrer en local.
- Aucun coût/service externe requis.
- Suffisant pour MVP académique.

**Compromis** :
- Non adapté au scaling horizontal (stockage non partagé).
- Pas de CDN, antivirus, ni politique de rétention avancée.

**Mitigation** :
- Chemin configurable (`UPLOAD_DIR`).
- Métadonnées fichier en base (`participation_media`).
- Exposition lecture `/uploads/**`.
- Limites de taille configurées (5MB/fichier, 20MB/requête).

## 6. Web admin : HTML/CSS/JS statique

**Décision** : panneau admin en fichiers statiques (`web/`) consommant l'API via Fetch.

**Raisons** :
- Démarrage rapide, zéro build frontend.
- Facile à servir localement (`python -m http.server 5500`).
- Montre clairement l'intégration API (login, dashboard, CRUD, modération).

**Compromis** :
- Pas de framework SPA (routing/state management limités).
- Pas de bundling ni typage frontend.

**Mitigation** : structure simple par pages (login, dashboard, challenges, moderation, categories, users, rewards, audit) + `api.js`/`app.js`/`styles.css`.

## 7. Android : Kotlin + XML + Retrofit

**Décision** : application Android native Kotlin avec vues XML, Retrofit, ViewBinding, EncryptedSharedPreferences.

**Raisons** :
- Correspond au livrable mobile attendu (Kotlin/XML).
- Retrofit adapté aux API REST JSON.
- ViewBinding réduit les erreurs de binding de vues.
- EncryptedSharedPreferences pour stocker le token/localement de manière plus sûre que des SharedPreferences simples.

**Architecture mobile (implémentée en source)** :
- `ui/` : Activities/Fragments (Auth, Main/BottomNav, Home, Challenges, ChallengeDetail, Leaderboard, Teams, Notifications).
- `network/` : client Retrofit + services API.
- `model/` : DTO/modèles.
- `storage/` : session/token.
- `util/` : helpers.

**Compromis** :
- Pas de Jetpack Compose (choix XML cohérent avec contrainte).
- L'exécution sur émulateur/appareil n'a pas été réalisée dans cet environnement.

**État vérifié (2026-12-20)** : compilation Android debug réussie localement (`gradle -p android assembleDebug`, Gradle 8.7) avec un SDK Android temporaire téléchargé sous `%LOCALAPPDATA%\Temp\opencode\android-sdk` (non committé ; `android/local.properties` reste ignoré). APK généré : `android/app/build/outputs/apk/debug/app-debug.apk` (7 738 385 octets). Corrections de build appliquées (encodage XML/Kotlin, layout gravity, fallback icône adaptive minSdk 24, import `ChallengeAdapter`). L'exécution sur émulateur/appareil reste **NOT RUN**.

## 8. Base de données : MySQL + scripts SQL

**Décision** : MySQL 8.4 avec scripts `database/schema.sql` et `database/data.sql`.

**Raisons** :
- SGBD relationnel adapté aux contraintes (FK, unique, checks).
- Scripts reproductibles pour démo et évaluation.
- Seed complet pour tester rapidement les rôles et flux.

**Points notables du schéma** :
- 16 tables couvrant auth, défis, participations, preuves, points, récompenses, équipes, favoris, notifications, audit.
- Unicité email, unicité (challenge_id,user_id) pour participation, unicité référence transaction de points.
- Index sur statuts/dates/champs de recherche utiles.

## 9. Gestion des erreurs & validation

**Décision** : Bean Validation (`@Valid`) + exceptions métier (`BadRequestException`, `NotFoundException`, `ForbiddenException`) + `GlobalExceptionHandler`.

**Raisons** :
- Réponses d'erreur cohérentes côté clients.
- Séparation claire entre erreurs de validation, auth, métier et ressource absente.

## 10. Observabilité / traçabilité

**Décision** : table `audit_logs` + notifications.

**Raisons** :
- Traçabilité des actions sensibles (seed, approbation/rejet, équipes, soumissions).
- Retour utilisateur sur le résultat de modération.

## 11. Limites assumées (MVP)

- Pas de refresh token / révocation JWT.
- Pas de pagination généralisée.
- Pas de déploiement cloud ni CI complète dans cet environnement.
- Pas d'exécution Android sur émulateur/appareil dans cet environnement (build APK debug déjà validé).
- Push GitHub non effectué (CLI `gh` absent / aucun remote Git configuré dans cet environnement).
