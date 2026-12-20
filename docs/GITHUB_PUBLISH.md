# Publication GitHub — EcoChallenge 2.0

Le dépôt local a été initialisé sur la branche `main`. Aucun `push`, aucune Pull Request et aucune issue n'ont été créés depuis cet environnement : GitHub CLI (`gh`) n'est pas installé et aucune authentification GitHub n'a été configurée.

## 1. Vérifier l'état local

```powershell
cd C:\Users\Med Ali\Documents\EcoChallenge
git status
git log --oneline -5
```

## 2. Créer le commit initial (si ce n'est pas déjà fait)

```powershell
git add -A
git commit -m "feat: livrer EcoChallenge 2.0 (backend JDBC, web admin, Android, docs)"
```

## 3. Publier avec Git seul (sans `gh`)

1. Créer le dépôt vide `EcoChallenge` sur https://github.com/new.
2. Copier l'URL HTTPS affichée par GitHub.
3. Ajouter le remote et pousser :

```powershell
git remote add origin https://github.com/<VOTRE_USER>/EcoChallenge.git
git branch -M main
git push -u origin main
```

Remplacer `<VOTRE_USER>` par votre nom d'utilisateur GitHub.

## 4. Alternative avec GitHub CLI (après installation et `gh auth login`)

```powershell
gh repo create EcoChallenge --public --source=. --remote=origin --push
```

Pour un dépôt privé :

```powershell
gh repo create EcoChallenge --private --source=. --remote=origin --push
```

## 5. Créer les issues suggérées

Les titres sont listés dans `docs/GITHUB_ISSUES.md`. Après installation de `gh` :

```powershell
gh issue create --title "[Backend] Ajouter tests JUnit/JdbcTemplate (repositories + services)" --body "Étendre la suite CoreServicesIntegrationTest existante (4 tests actuellement verts)."
```

## Règles de sécurité

- Ne jamais committer `.env`, `application-local.yml`, `android/local.properties`, les rotations de secrets ou les uploads réels.
- Ne jamais utiliser `git push --force`.
- Le mot de passe de démonstration `Password123!` et les comptes seed sont intentionnellement documentés pour le projet universitaire ; aucune clé API ou secret de production n'est inclus.
