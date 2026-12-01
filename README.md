# 🚗 AutoLoc — Location de véhicules avec Spring Boot & Angular

**Java 21 · Spring Boot · Angular 21 · PostgreSQL · Docker · Jenkins**

Une application full-stack qui relie une interface Angular à une API REST Java sécurisée, avec gestion des réservations, tests automatisés et déploiement Docker Compose.

[Fonctionnalités](#-fonctionnalités) · [Architecture](#-technologies-et-architecture) · [Installation](#-installation-et-configuration) · [Tests](#-tests-automatisés) · [Documentation](#-documentation)

AutoLoc est une application personnelle à vocation professionnelle qui centralise le catalogue de véhicules et le suivi des réservations. Angular communique avec une API REST Spring Boot ; seul le backend accède à PostgreSQL.

## ✨ Fonctionnalités

- Inscription CLIENT, connexion et déconnexion avec session Spring Security, BCrypt et protection CSRF.
- Consultation du profil et modification du nom et du prénom.
- Gestion des utilisateurs et de leurs rôles CLIENT, AGENT et ADMIN par un administrateur.
- Gestion des catégories et de leurs tarifs par ADMIN ; gestion des véhicules par ADMIN et AGENT.
- Catalogue public, filtres et recherche de disponibilité sur une période.
- Création, consultation et annulation de ses réservations par CLIENT.
- Suivi et transitions de statut des réservations par AGENT et ADMIN, avec historique.

Le prix est calculé côté backend à partir du tarif de la catégorie, puis enregistré dans la réservation. La date de début est incluse et la date de fin exclue : du 10 au 13 représente trois jours. Une transaction avec verrouillage du véhicule protège contre les réservations concurrentes.

## 🛠️ Technologies et architecture

| Domaine | Technologies utilisées |
| --- | --- |
| Backend | Java 21, Spring Boot 4.1.2, Spring Web, Data JPA, Validation, Security, Maven |
| Frontend | Angular 21 standalone, TypeScript, HTML, CSS, HttpClient |
| Base de données | PostgreSQL 17 dans Docker ; Supabase utilisé pendant le développement |
| Tests | JUnit, Mockito, Vitest et Selenium WebDriver avec Chrome |
| DevOps | Docker, Docker Compose, Nginx, Jenkins Windows, GitLab Container Registry, webhook GitLab et ngrok |

```text
Navigateur → Angular servi par Nginx → /api → Spring Boot → PostgreSQL
Git Push sur main → Webhook GitLab → ngrok → Jenkins → Tests → Images → Deploy
```

Le backend suit l'organisation Controller → Service (interface) → ServiceImpl → Repository → Model dans le package `com.locationvoitures`.

### ☕ Un backend Java structuré

- **API REST** : Controllers dédiés à l'authentification, aux utilisateurs, aux catégories, aux véhicules et aux réservations.
- **Responsabilités séparées** : les Controllers traitent HTTP, les Services portent les règles métier et les Repositories assurent l'accès aux données.
- **Persistance JPA** : entités liées par des clés étrangères, contraintes PostgreSQL et montants calculés avec `BigDecimal`.
- **Sécurité** : authentification par session, mots de passe hachés avec BCrypt, contrôle des rôles et protection CSRF.
- **Cohérence métier** : calcul du prix côté serveur, historique des statuts et verrouillage pessimiste pendant la création d'une réservation.

### 🅰️ Un frontend Angular organisé

- **Composants standalone** avec fichiers TypeScript, HTML et CSS séparés.
- **Services injectables** pour centraliser les appels HTTP et l'état de la session.
- **HttpClient et Observable** pour charger les données et traiter les réponses asynchrones.
- **Routing et guards** pour les espaces CLIENT, AGENT et ADMIN ; les droits restent également contrôlés par Spring Security.
- **Formulaires validés**, messages d'erreur, états de chargement et composants réutilisables pour les cartes de véhicules.
- **Templates `@if` et `@for`**, interfaces TypeScript et filtres de catalogue par texte, catégorie et tarif maximal.

### 👥 Des rôles aux responsabilités précises

| Rôle | Principales actions |
| --- | --- |
| Visiteur | Consulter le catalogue, filtrer, rechercher une disponibilité et s'inscrire |
| CLIENT | Gérer son profil, créer et consulter ses réservations, annuler celles autorisées |
| AGENT | Gérer les véhicules et suivre les réservations |
| ADMIN | Gérer aussi les catégories, les utilisateurs et leurs rôles |

### 📅 Des règles de réservation explicites

1. Le client est identifié par sa session, jamais par un identifiant librement fourni dans le JSON.
2. Les dates doivent former une période valide, sans départ dans le passé.
3. Les véhicules en maintenance ou hors service sont exclus.
4. Les réservations `EN_ATTENTE`, `CONFIRMEE` et `EN_COURS` bloquent les périodes qui se chevauchent.
5. Le tarif de la catégorie est copié dans la réservation pour conserver le prix appliqué.
6. Chaque changement de statut est enregistré dans l'historique.

```text
EN_ATTENTE → CONFIRMEE → EN_COURS → TERMINEE
     └─────────┴────────→ ANNULEE (annulation CLIENT autorisée)
```

L'annulation est possible depuis `EN_ATTENTE` ou `CONFIRMEE`. Une réservation annulée ou terminée ne bloque plus la disponibilité. Le seul statut véhicule `LOUE` n'interdit pas toutes les réservations futures.

### 🗄️ Modèle de données

| Entité | Responsabilité |
| --- | --- |
| `Utilisateur` | Identité, email unique, hash du mot de passe et rôle |
| `Categorie` | Nom unique et tarif journalier |
| `Vehicule` | Informations du véhicule, immatriculation unique, statut et catégorie |
| `Reservation` | Client, véhicule, période, tarif appliqué, total et statut |
| `HistoriqueEtatReservation` | Statuts successifs et dates de changement |
| `Facture` | Entité présente dans le schéma, sans paiement ni génération de factures |

### 🌐 Quelques endpoints de l'API

| Méthode | Route | Usage |
| --- | --- | --- |
| POST | `/api/auth/register` | Inscription CLIENT |
| POST | `/api/auth/login` | Connexion |
| POST | `/api/auth/logout` | Déconnexion et invalidation de session |
| GET / PUT | `/api/utilisateurs/me` | Consultation et modification du profil |
| GET | `/api/vehicules` | Catalogue |
| GET | `/api/vehicules/disponibles?dateDebut=2027-03-10&dateFin=2027-03-13` | Disponibilité sur une période d'exemple |
| POST | `/api/reservations` | Création d'une réservation |
| GET | `/api/reservations/me` | Réservations du client connecté |
| PUT | `/api/reservations/{id}/annuler` | Annulation autorisée |
| PUT | `/api/reservations/{id}/statut` | Transition de statut par AGENT ou ADMIN |

Les opérations d'écriture nécessitent le jeton CSRF et, selon l'endpoint, une session avec le rôle approprié. Les dates d'exemple sont à adapter à la date d'exécution.

## 📁 Structure du dépôt

| Chemin | Rôle |
| --- | --- |
| `backend/` | API Spring Boot, tests Java et Dockerfile |
| `frontend/` | Angular, tests Vitest, Nginx et Dockerfile |
| `db/schema.sql` | Six tables et contraintes PostgreSQL |
| `db/seed.sql` | Catalogue de démonstration idempotent, sans compte utilisateur |
| `tests-e2e/` | Cinq scénarios Selenium avec Maven |
| `docs/` | Documentation technique et démonstration |
| `docker-compose.yml` | Construction et exécution Local/CI |
| `docker-compose.deploy.yml` | Déploiement des images publiées, sans construction |
| `Jenkinsfile` | Pipeline CI/CD Windows |

## ⚙️ Prérequis

Pour la pile conteneurisée : Git, Docker Desktop avec moteur Linux et Docker Compose. Les commandes s'exécutent dans PowerShell depuis la racine du dépôt.

Pour compiler et tester hors Docker : Java 21, Maven, Node.js 24 avec npm 11 et Chrome pour Selenium. Jenkins utilise ces outils sur son nœud intégré Windows ; `NODE24_HOME` doit désigner le dossier de Node 24 et `JAVA_HOME` un JDK 21.

## 🚀 Installation et configuration

Cloner le dépôt GitHub :

```powershell
git clone https://github.com/anassrh/location-des-voitures.git
Set-Location location-des-voitures
```

| Variable | Utilisation |
| --- | --- |
| `POSTGRES_PASSWORD` | Mot de passe PostgreSQL Local ; credential dédié dans la CI |
| `FRONTEND_PORT`, `BACKEND_PORT` | Ports Local, par défaut 4200 et 8081 dans Compose |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Connexion JDBC Spring Boot, fournie automatiquement par Compose |
| `DEPLOY_POSTGRES_PASSWORD` | Mot de passe de la base Deploy existante |
| `IMAGE_TAG` | SHA Git publié, commun aux images backend et frontend Deploy |

Ne jamais versionner de mot de passe. `.env` et ses variantes sont ignorés ; `.env.example` contient un emplacement vide. Les exemples utilisent des variables du processus PowerShell. Pour un volume existant, utiliser son mot de passe actuel : changer la variable ne change pas le mot de passe enregistré en base.

### Lancement Local

Choisir un mot de passe local distinct de celui de Supabase. Cette saisie ne l'affiche pas et ne l'enregistre pas dans l'historique des commandes :

```powershell
$saisie = Read-Host 'Mot de passe PostgreSQL Local' -AsSecureString
$env:POSTGRES_PASSWORD = (New-Object System.Net.NetworkCredential('', $saisie)).Password
$env:FRONTEND_PORT = '14200'
$env:BACKEND_PORT = '18081'
docker compose --env-file .env.example -f docker-compose.yml -p autoloc-local up -d --build
docker compose --env-file .env.example -f docker-compose.yml -p autoloc-local ps
```

Attendre PostgreSQL Healthy et le backend prêt. Sur une nouvelle base locale, charger le catalogue :

```powershell
Get-Content -Raw -Encoding UTF8 db/seed.sql |
    docker compose --env-file .env.example -f docker-compose.yml -p autoloc-local exec -T db psql -X -v ON_ERROR_STOP=1 -U autoloc -d autoloc
```

Le schéma est initialisé uniquement sur un volume vide. Le seed contient trois catégories et six véhicules ; sa réexécution n'insère pas de doublons et ne réinitialise pas les enregistrements existants. Ces commandes ciblent uniquement Local.

| Accès | Adresse |
| --- | --- |
| Application Local avec les commandes ci-dessus | http://localhost:14200 |
| Backend Local | http://localhost:18081 |
| Application Deploy validée | http://localhost:34200 |
| Backend Deploy | http://localhost:38081 |
| Jenkins local | http://localhost:8085 |

PostgreSQL n'a pas de port publié sur l'hôte. Le démarrage et l'arrêt de Deploy sont détaillés dans le [guide DevOps](docs/devops.md).

### Comptes

Le seed ne crée aucun compte utilisateur. L'inscription depuis `/inscription` crée un CLIENT. Aucun identifiant ni mot de passe personnel n'est publié ; les comptes ADMIN et AGENT de démonstration doivent être préparés séparément par une personne autorisée. Selenium crée ses propres comptes fictifs sur l'environnement de test.

## 🧪 Tests automatisés

```powershell
$env:AUTOLOC_TEST_POSTGRES = 'false'
mvn -f backend/pom.xml test
Push-Location frontend
npm ci
npm test
Pop-Location
# La pile Local et son catalogue doivent être prêts pour Selenium.
mvn -f tests-e2e/pom.xml "-Dautoloc.url=http://localhost:14200" test
```

Selenium crée des données dédiées : l'exécuter sur Local ou CI, pas sur Deploy ni Supabase. Le build Jenkins #13 a validé **14 tests backend, 4 tests frontend et 5 tests Selenium**, soit 23 réussites ; un test PostgreSQL optionnel a été ignoré. Il s'agit du résultat de référence, pas d'une exécution à chaque lecture de ce document.

| Niveau | Outils | Vérifications principales |
| --- | --- | --- |
| Unitaire backend | JUnit et Mockito | Prix, conflits, création et transitions de réservation |
| Intégration HTTP | Spring Boot, MockMvc et Mockito | Authentification, sessions, CSRF, rôles et endpoints, avec repositories simulés |
| Intégration PostgreSQL optionnelle | JUnit et PostgreSQL | Une seule réservation acceptée en cas de demandes concurrentes |
| Unitaire frontend | Vitest et outils de test Angular | Fonctions de période, messages d'erreur et requête HTTP du service véhicule |
| Parcours E2E | Selenium et JUnit | Inscription, connexion, filtre, réservation/annulation et déconnexion |

Pour cibler une suite backend :

```powershell
mvn -f backend/pom.xml "-Dtest=ReservationServiceTest" test
mvn -f backend/pom.xml "-Dtest=AuthentificationTest" test
```

Les rapports XML backend et Selenium se trouvent dans leurs dossiers `target/surefire-reports/`. Vitest produit `frontend/test-results/junit.xml`. Jenkins publie ces rapports et archive les captures Selenium disponibles en cas d'échec.

## 🔄 Pipeline CI/CD et statut

Le pipeline effectue le checkout, vérifie les prérequis, exécute les tests backend/frontend, compile, construit les images et démarre une pile CI isolée. Après le seed et Selenium, il publie les deux images avec le SHA testé, puis les déploie dans `autoloc-deploy`. Les rapports sont publiés et les conteneurs CI nettoyés en fin de build, y compris en cas d'échec.

Le build #13, déclenché automatiquement après un véritable Push sur `main` via GitLab et ngrok, s'est terminé avec `SUCCESS`. Le déploiement est local ; aucun hébergement Cloud n'est configuré dans ce sprint. Trois catégories et six véhicules ont été constatés dans Deploy lors de l'audit final.

```text
GitLab : Push sur main
  → Webhook HTTPS via ngrok
  → Checkout et vérification des outils
  → Tests backend et frontend
  → Compilation Java et Angular
  → Docker Build et pile CI isolée
  → Seed PostgreSQL CI et attente de disponibilité
  → Tests Selenium
  → Docker Push : backend et frontend tagués avec le SHA Git
  → Docker Deploy : téléchargement et démarrage sans reconstruction
  → Rapports et nettoyage des conteneurs CI
```

| Environnement | Frontend | Backend | Particularité |
| --- | --- | --- | --- |
| Local | `14200` | `18081` | Images construites depuis le dépôt |
| CI | `24200` | `28081` | Projet isolé pour chaque build Jenkins |
| Deploy | `34200` | `38081` | Images GitLab Registry et volume PostgreSQL persistant |

Les ports indiqués sont publiés sur `127.0.0.1`. Les secrets proviennent de variables d'environnement ou de Jenkins Credentials. Le nettoyage CI ne cible pas le volume Deploy.

> Le pipeline automatique est configuré sur GitLab. Une publication sur ce miroir GitHub ne déclenche pas à elle seule le webhook GitLab.

## 📚 Documentation

- [Architecture, pipeline et exploitation DevOps](docs/devops.md)
- [Démonstration technique de 5 à 10 minutes](docs/demonstration.md)
- [Validation du webhook](docs/validation-webhook.md)
- [Tests unitaires et intégration HTTP](docs/tests-unitaires.md)
- [Tests Selenium](tests-e2e/README.md)
