# Architecture et exploitation DevOps AutoLoc

## Architecture existante

Angular est compilé avec Node.js 24. Nginx sert les fichiers de `dist/autoloc/browser`, gère le rafraîchissement des routes Angular et transmet `/api` à Spring Boot. Le navigateur utilise une origine commune : cookies de session et jeton CSRF passent par Nginx. La configuration ne supprime pas les en-têtes Cookie et Set-Cookie.

Spring Boot utilise Java 21 et Spring Data JPA pour accéder à PostgreSQL. Les variables JDBC sont injectées au démarrage. `spring.jpa.hibernate.ddl-auto=validate` vérifie le schéma existant sans créer ni modifier les tables.

Les Dockerfiles ont deux étapes : compilation Maven puis JRE pour le backend ; compilation Node puis Nginx pour le frontend. Les contextes de construction sont limités par les fichiers `.dockerignore`.

Jenkins orchestre les tests, la construction, la publication et le déploiement depuis Windows. GitLab héberge le code privé et le Container Registry. Un webhook transmet les Push Events sur `main` à Jenkins par un tunnel HTTPS ngrok. L'application Deploy reste accessible localement ; ngrok sert uniquement au webhook.

## Environnements et ports

| Environnement | Projet Compose | Frontend hôte | Backend hôte | Données |
| --- | --- | --- | --- | --- |
| Local validé | `autoloc-local` | 14200 | 18081 | `autoloc-local_postgres_data` |
| CI | `autoloc-ci-<identifiant-job>-<build>` | 24200 | 28081 | Volume propre au projet du build |
| Deploy | `autoloc-deploy` | 34200 | 38081 | `autoloc-deploy_postgres_data` |

Les ports sont liés à `127.0.0.1`. Le fichier `docker-compose.yml` propose par défaut 4200 et 8081 ; les ports Local ci-dessus proviennent des variables de lancement du README. Jenkins fixe explicitement 24200 et 28081. Deploy fixe 34200 et 38081 dans son fichier Compose.

Dans les conteneurs, Nginx écoute sur 80, Spring Boot sur 8081 et PostgreSQL sur 5432. PostgreSQL n'a aucun port publié sur Windows. Jenkins est accessible sur `http://localhost:8085`.

## Conteneurs, réseaux et persistance

Les deux fichiers Compose définissent `frontend`, `backend` et `db`. Chaque projet possède ses propres réseaux `acces` et `interne` ; `interne` est déclaré interne. PostgreSQL est uniquement sur ce réseau. Le frontend et le backend rejoignent les deux réseaux.

Le frontend utilise `API_UPSTREAM=backend:8081`. Nginx conserve l'URI `/api` et transmet les informations de proxy. Hors Compose, l'image frontend prévoit `host.docker.internal:8081` comme valeur par défaut pour Docker Desktop.

Le backend attend le healthcheck PostgreSQL `pg_isready`. Le frontend attend le démarrage du backend, ce qui ne garantit pas à lui seul la disponibilité de l'API ; Jenkins effectue donc des contrôles HTTP supplémentaires.

Le volume `postgres_data` est préfixé par le projet Compose. `db/schema.sql` est monté en lecture seule dans `/docker-entrypoint-initdb.d/01-schema.sql` et exécuté uniquement lors de la première initialisation d'un volume vide. `db/seed.sql` est chargé explicitement en CI ; il n'est pas rejoué à chaque déploiement. Deploy conserve ainsi son catalogue et ses comptes.

Un volume persistant protège des recréations de conteneurs ; il ne remplace pas une sauvegarde. Le pipeline ne fournit pas de sauvegarde ni de restauration automatique.

## Variables et credentials

| Contexte | Configuration |
| --- | --- |
| Local | `POSTGRES_PASSWORD`, `FRONTEND_PORT`, `BACKEND_PORT` |
| Backend via Compose | `DB_URL=jdbc:postgresql://db:5432/autoloc`, `DB_USERNAME=autoloc`, `DB_PASSWORD` injecté |
| Deploy | `IMAGE_TAG` et `DEPLOY_POSTGRES_PASSWORD` |
| Agent Jenkins | `JAVA_HOME`, `NODE24_HOME`, outils disponibles dans PATH |
| Tests CI | `AUTOLOC_URL=http://localhost:24200`, `AUTOLOC_TEST_POSTGRES=false` |

Jenkins utilise les credentials suivants sans enregistrer leurs valeurs dans le dépôt :

- `autoloc-ci-postgres-password` : Secret text, valeur par défaut du paramètre `DB_CREDENTIAL_ID`.
- `autoloc-gitlab-registry` : Username with password pour lire et publier les images.
- `autoloc-deploy-postgres` : Secret text pour le mot de passe PostgreSQL Deploy existant.

Le credential SCM est sélectionné dans le job Pipeline depuis SCM. Le secret du webhook est configuré dans le déclencheur du job et dans GitLab ; il est distinct de ces identifiants. Les authtokens ngrok restent hors du dépôt.

Changer une variable de mot de passe ne modifie pas le compte d'un volume PostgreSQL déjà initialisé. Pour Deploy, toujours utiliser le mot de passe actuel de ce volume.

## Pipeline Jenkins dans son ordre réel

Le job `autoloc-ci-cd` s'exécute sur le nœud `built-in` Windows, avec PowerShell et des commandes `bat`. Les builds concurrents sont désactivés et le timeout global est de 45 minutes.

| Étape | Fonctionnement |
| --- | --- |
| Checkout GitLab | `checkout scm`, mémorisation du SHA et nom de projet CI propre au build |
| Prérequis Windows | Vérifie Node 24, npm 11, Maven avec Java 21, Git, Docker Linux, Compose et les ports CI libres ; supprime les anciens rapports locaux |
| Tests backend | `mvn.cmd -B -ntp -f backend/pom.xml clean test` |
| Tests frontend | `npm.cmd ci`, puis `npm.cmd test` dans `frontend` |
| Build applications | Package Maven sans rejouer les tests, build Angular et nettoyage du répertoire Maven E2E |
| Docker Build et démarrage CI | Vérifie Compose, construit les images puis lance le projet CI sans nouvelle construction |
| Seed et disponibilité CI | Charge le catalogue dans PostgreSQL CI puis attend le frontend et les six véhicules |
| Tests Selenium | Cinq scénarios Chrome headless sur le port 24200 |
| Docker Push | Vérifie la branche et le SHA, récupère les images exactes des conteneurs testés et publie backend/frontend |
| Docker Deploy | Authentifie Docker, télécharge les images du SHA publié, démarre Deploy sans reconstruction, attend PostgreSQL Healthy et les deux API |
| Fin de build (`post always`) | Publie les rapports JUnit et captures éventuelles, puis nettoie uniquement les conteneurs et réseaux du projet CI courant |

La publication est limitée à `main`, hors contexte de merge request, avec contrôle du commit par rapport à `origin/main`. Deploy n'est exécuté qu'après la publication réussie des deux images du même SHA :

```text
registry.gitlab.com/anasrhouzladi86/location-voitures/backend:<SHA>
registry.gitlab.com/anasrhouzladi86/location-voitures/frontend:<SHA>
```

Les images CI ont des noms dynamiques ; le pipeline utilise leurs identifiants réels, pas un nom d'image fixe. Le login Docker utilise `--password-stdin`, une transmission UTF-8 sans BOM et une configuration temporaire supprimée après logout. L'encodage initial de la console est restauré.

Deploy utilise `docker compose pull`, puis `up -d --no-build`. Le fichier Deploy ne contient pas de `build:`. Il ne réinitialise pas PostgreSQL et ne charge pas le seed. Le contrôle final attend des réponses JSON valides des API ; il ne compare pas automatiquement le nombre d'enregistrements et n'effectue pas de retour à une version précédente.

Le nettoyage CI vérifie le préfixe et le nom exact du projet du build. Il conserve les volumes et ne cible pas `autoloc-deploy` ni `autoloc-local`. Les anciens volumes CI peuvent donc s'accumuler ; leur gestion reste une opération distincte à contrôler.

## Tests et preuves de validation

Le build #13 a été déclenché par un véritable Push GitLab sur `main` et s'est terminé avec `SUCCESS` : 14 tests backend, 4 tests frontend et 5 tests Selenium réussis ; un test PostgreSQL optionnel ignoré. Les tests HTTP backend utilisent des repositories simulés ; les scénarios Selenium traversent la pile CI et PostgreSQL Docker.

| Résultats | Emplacement |
| --- | --- |
| Backend JUnit | `backend/target/surefire-reports/TEST-*.xml` |
| Frontend Vitest | `frontend/test-results/junit.xml` |
| Selenium JUnit | `tests-e2e/target/surefire-reports/TEST-*.xml` |
| Captures Selenium en cas d'échec | `tests-e2e/target/screenshots/*.png` |

Les commandes de tests sont dans le [README](../README.md), le [guide des tests unitaires](tests-unitaires.md) et le [guide Selenium](../tests-e2e/README.md).

## Webhook et ngrok

Le plugin Jenkins GitLab reçoit les notifications sur `/project/autoloc-ci-cd`. Le job utilise un filtre de branche `^main$` et un secret de webhook. La politique ngrok inspectée refuse toute requête dont la méthode n'est pas POST ou dont le chemin n'est pas exactement celui du webhook. Aucune URL temporaire ni aucun secret n'est nécessaire dans cette documentation.

Jenkins conserve son authentification, interdit la lecture anonyme et garde CSRF activé. La politique chargée a été inspectée, mais le refus effectif des routes d'administration depuis Internet reste à contrôler manuellement. Lors de l'audit, le déclenchement sur commentaires était encore activé dans le job ; sa désactivation reste à examiner pour limiter strictement les événements aux Push. Une notification répétée peut créer un nouveau build : l'interdiction des builds concurrents n'est pas une déduplication.

Le tunnel doit être actif pour recevoir les notifications ; il ne publie pas l'application AutoLoc. Voir la [validation du webhook](validation-webhook.md).

## Commandes d'exploitation PowerShell

Toutes les commandes suivantes sont à lancer depuis la racine du dépôt. Elles sont fournies pour une utilisation manuelle ultérieure ; leur présence ne signifie pas qu'elles ont été exécutées pendant la rédaction.

### Local

Configurer les variables selon le [README](../README.md), en conservant le mot de passe du volume Local existant. Puis :

```powershell
# Démarrer avec construction des images locales.
docker compose --env-file .env.example -f docker-compose.yml -p autoloc-local up -d --build
# Vérifier et consulter les logs.
docker compose --env-file .env.example -f docker-compose.yml -p autoloc-local ps
docker compose --env-file .env.example -f docker-compose.yml -p autoloc-local logs --tail 100
# Arrêter sans supprimer les conteneurs ni les données.
docker compose --env-file .env.example -f docker-compose.yml -p autoloc-local stop
# Relancer les conteneurs arrêtés.
docker compose --env-file .env.example -f docker-compose.yml -p autoloc-local start
```

### Deploy : préparation de la session

Saisir le SHA complet d'un commit dont les deux images ont déjà été publiées et le mot de passe actuel de PostgreSQL Deploy. Ne pas déduire le tag du dernier commit local s'il n'a pas été publié.

```powershell
$env:IMAGE_TAG = Read-Host 'SHA Git publié pour backend et frontend'
if ($env:IMAGE_TAG -notmatch '^[0-9a-f]{40}$') { throw 'SHA Git complet requis.' }
$saisie = Read-Host 'Mot de passe PostgreSQL Deploy existant' -AsSecureString
$env:DEPLOY_POSTGRES_PASSWORD = (New-Object System.Net.NetworkCredential('', $saisie)).Password
```

Si un téléchargement manuel exige une authentification au registre privé, utiliser la saisie interactive de Docker. Fournir un compte autorisé en lecture et saisir son token à l'invite Password, jamais dans la commande :

```powershell
$utilisateurRegistre = Read-Host 'Utilisateur du registre GitLab'
docker login registry.gitlab.com --username $utilisateurRegistre
```

Ce login manuel peut conserver une connexion dans le gestionnaire d'identifiants Docker ; exécuter le logout après les téléchargements. Jenkins utilise pour sa part une configuration temporaire indépendante.

### Deploy : télécharger et démarrer une version publiée

```powershell
docker compose --env-file .env.example -f docker-compose.deploy.yml -p autoloc-deploy config --quiet
if ($LASTEXITCODE -ne 0) { throw 'Configuration Deploy invalide.' }
docker compose --env-file .env.example -f docker-compose.deploy.yml -p autoloc-deploy pull
if ($LASTEXITCODE -ne 0) { throw 'Téléchargement des images en échec.' }
docker compose --env-file .env.example -f docker-compose.deploy.yml -p autoloc-deploy up -d --no-build
if ($LASTEXITCODE -ne 0) { throw 'Démarrage Deploy en échec.' }
docker logout registry.gitlab.com
```

Le mot de passe et le SHA doivent rester définis dans cette session pour les commandes Compose ci-dessous, même celles qui ne se connectent pas à PostgreSQL, car Compose interpole son fichier.

### Deploy : vérifier les conteneurs, logs et données

```powershell
docker compose --env-file .env.example -f docker-compose.deploy.yml -p autoloc-deploy ps
docker compose --env-file .env.example -f docker-compose.deploy.yml -p autoloc-deploy logs --tail 100
docker inspect autoloc-deploy-db-1 --format '{{.State.Health.Status}}'
docker volume inspect autoloc-deploy_postgres_data
Invoke-WebRequest 'http://localhost:34200/' -UseBasicParsing
@(Invoke-RestMethod 'http://localhost:34200/api/categories').Count
@(Invoke-RestMethod 'http://localhost:34200/api/vehicules').Count
docker compose --env-file .env.example -f docker-compose.deploy.yml -p autoloc-deploy exec -T db psql -X -v ON_ERROR_STOP=1 -U autoloc -d autoloc -c 'SELECT COUNT(*) AS categories FROM categorie; SELECT COUNT(*) AS vehicules FROM vehicule;'
```

Le catalogue de référence contient trois catégories et six véhicules. Les requêtes SQL ci-dessus sont en lecture seule. Ne pas partager des logs sans vérifier qu'ils ne contiennent pas d'informations personnelles.

### Deploy : arrêter et relancer sans perte de données

```powershell
docker compose --env-file .env.example -f docker-compose.deploy.yml -p autoloc-deploy stop
docker compose --env-file .env.example -f docker-compose.deploy.yml -p autoloc-deploy start
```

Attendre PostgreSQL Healthy et la disponibilité des API après la relance. Ces commandes conservent les conteneurs et le volume. Ne pas supprimer le volume pour redémarrer, changer de version ou rejouer le schéma. Ne pas recharger le seed à chaque déploiement.

Après les opérations, retirer les mots de passe de la session PowerShell :

```powershell
Remove-Item Env:POSTGRES_PASSWORD -ErrorAction SilentlyContinue
Remove-Item Env:DEPLOY_POSTGRES_PASSWORD -ErrorAction SilentlyContinue
Remove-Variable saisie -ErrorAction SilentlyContinue
```
