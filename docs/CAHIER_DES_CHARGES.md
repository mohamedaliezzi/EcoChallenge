# Cahier des charges — EcoChallenge 2.0

## 1. Contexte

EcoChallenge 2.0 est une application de gamification écologique destinée à encourager des comportements responsables (tri, mobilité douce, économie d'énergie/eau, zéro déchet). Les utilisateurs réalisent des défis, soumettent des preuves, reçoivent des points après modération et suivent leur progression via un classement.

## 2. Objectifs

### Objectifs produit
- Permettre la gestion de défis écologiques.
- Permettre aux participants de soumettre des preuves.
- Permettre aux modérateurs/admins de valider ou refuser les preuves.
- Attribuer des points de manière fiable (sans double comptage).
- Fournir un tableau de bord admin et une application mobile participante.

### Objectifs pédagogiques / projet
- Livrer un MVP démontrable end-to-end.
- Avoir une base de code structurée (backend/web/android/database/docs).
- Permettre un travail en équipe de 3 sans conflits majeurs.

## 3. Périmètre

### Inclus (MVP implémenté)
- Authentification JWT, rôles PARTICIPANT/MODERATOR/ADMIN.
- Gestion catégories/défis.
- Soumission de participation avec preuve (upload).
- Modération approbation/rejet avec commentaire.
- Points, transactions, classement, récompenses (consultation).
- Équipes, favoris, notifications.
- Dashboard admin et audit logs.
- Web admin statique.
- Source Android Kotlin/XML.

### Hors périmètre / non garanti
- Déploiement production cloud.
- Notifications push mobiles.
- Réinitialisation mot de passe par email.
- Paiement / e-commerce réel.
- Vérification IA des preuves.
- Exécution Android sur émulateur/appareil non réalisée dans cet environnement (build debug APK déjà validé localement avec SDK temporaire).

## 4. Acteurs

| Acteur | Responsabilités |
|---|---|
| Visiteur | Consulter défis/catégories/classements publics |
| Participant | S'inscrire, se connecter, participer, consulter ses points/notifications, rejoindre équipe, gérer favoris |
| Modérateur | Valider/rejeter les participations, consulter dashboard/audit |
| Administrateur | Gérer catégories/défis, superviser la plateforme |

## 5. User stories

### Authentification
- En tant que visiteur, je peux créer un compte afin d'accéder aux défis.
- En tant qu'utilisateur, je peux me connecter afin d'obtenir une session sécurisée.
- En tant qu'utilisateur, je peux consulter mon profil.

### Défis
- En tant que participant, je peux consulter la liste des défis actifs.
- En tant que participant, je peux filtrer les défis par statut/catégorie/difficulté/recherche.
- En tant qu'admin, je peux créer/modifier/supprimer un défi.

### Participation
- En tant que participant, je peux soumettre une preuve (texte + fichier) pour un défi actif.
- En tant que participant, je ne peux pas soumettre deux fois le même défi.
- En tant que participant, je peux consulter l'état de mes participations.

### Modération
- En tant que modérateur, je peux voir les participations en attente.
- En tant que modérateur, je peux approuver une participation avec commentaire.
- En tant que modérateur, je peux rejeter une participation avec motif.
- En tant que système, je n'attribue les points qu'une seule fois même en cas de double approbation.

### Gamification
- En tant que participant, je peux voir mon total de points.
- En tant qu'utilisateur, je peux consulter le classement global/hebdo/mensuel.
- En tant qu'utilisateur, je peux consulter les récompenses disponibles.

### Social
- En tant que participant, je peux créer/rejoindre/quitter une équipe.
- En tant que participant, je peux ajouter/retirer un défi en favori.
- En tant que participant, je peux recevoir et marquer des notifications comme lues.

### Administration
- En tant qu'admin, je peux consulter un dashboard de statistiques.
- En tant qu'admin, je peux consulter les logs d'audit.

## 6. Exigences fonctionnelles

| ID | Exigence | Priorité | Statut |
|---|---|---:|---|
| RF-01 | Inscription utilisateur | Haute | Implémenté |
| RF-02 | Connexion JWT | Haute | Implémenté |
| RF-03 | Profil utilisateur (lecture/maj) | Haute | Implémenté |
| RF-04 | CRUD catégories (admin) | Haute | Implémenté |
| RF-05 | CRUD défis (admin) | Haute | Implémenté |
| RF-06 | Liste/filtre défis | Haute | Implémenté |
| RF-07 | Soumission participation multipart (`files`, `description`) | Haute | Implémenté |
| RF-08 | Liste participations perso / détail | Haute | Implémenté |
| RF-09 | File modération pending/all | Haute | Implémenté |
| RF-10 | Approve/reject participation | Haute | Implémenté |
| RF-11 | Attribution points idempotente | Haute | Implémenté / Vérifié |
| RF-12 | Notifications modération | Moyenne | Implémenté |
| RF-13 | Leaderboard users périodes | Haute | Implémenté |
| RF-14 | Leaderboard équipes | Moyenne | Implémenté |
| RF-15 | Teams create/join/leave/list | Moyenne | Implémenté |
| RF-16 | Favorites add/remove/list | Moyenne | Implémenté |
| RF-17 | Rewards list / my rewards | Moyenne | Implémenté (consultation) |
| RF-18 | Admin dashboard | Haute | Implémenté |
| RF-19 | Audit logs | Moyenne | Implémenté |
| RF-20 | App Android consomme API | Haute | Source implémentée / APK debug compilé localement / exécution émulateur-appareil non réalisée |

## 7. Exigences non fonctionnelles

### Sécurité
- Hash mot de passe BCrypt.
- JWT signé, expiration configurable.
- Contrôle d'accès par rôle.
- CORS configurable.
- Secrets via variables d'environnement (pas de secret hardcodé dans la doc).

### Fiabilité
- Transactions pour opérations critiques.
- Idempotence approbation/points.
- Contraintes DB (FK, unique, checks).

### Performance (MVP)
- Réponses JSON simples.
- Index DB sur statuts, catégories, dates.
- Pagination à ajouter si montée en charge.

### Maintenabilité
- Architecture en couches.
- DTO/request-response séparés.
- Scripts DB versionnés.
- Documentation dans `docs/`.

### Utilisabilité
- Web admin simple, utilisable en démo.
- Android en flux participant clair (login, défis, preuve, statut).

## 8. Contraintes

- Stack imposée : Spring Boot, MySQL, HTML/CSS/JS, Kotlin/XML Android.
- Équipe de 3 personnes.
- Délai court (MVP).
- Environnement local Windows.
- Dépendances outils pouvant manquer (Maven PATH, SDK Android complet sur poste étudiant, GitHub CLI).

## 9. Données / règles métier

- Une participation est unique par couple (challenge, utilisateur).
- Un défi doit être `ACTIVE` pour accepter une soumission.
- Seules les participations `PENDING` peuvent être approuvées/rejetées.
- L'approbation crédite les points du défi une seule fois.
- Référence transaction : `PARTICIPATION:{id}:APPROVE`.
- Un utilisateur ne peut appartenir qu'à une seule équipe (règle service).

## 10. Critères d'acceptation (MVP)

- Un utilisateur peut se connecter et obtenir un JWT.
- Un participant peut soumettre une preuve.
- Un modérateur peut approuver/rejeter.
- Les points augmentent correctement après approbation.
- Une double approbation ne double pas les points.
- Le dashboard web affiche les données réelles.
- La base peut être recréée depuis les scripts SQL.
