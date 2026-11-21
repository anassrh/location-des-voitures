# Démonstration technique AutoLoc

Durée cible : huit à neuf minutes. Utiliser l'application Deploy existante et le build Jenkins #13. Aucune relance de pipeline ni modification des données n'est nécessaire pour présenter les preuves.

## Préparation

Ouvrir les onglets de l'application `http://localhost:34200`, Jenkins `http://localhost:8085` avec le build #13 et le projet GitLab. Préparer le Jenkinsfile, les rapports de tests et la vue Container Registry. Masquer les secrets et informations personnelles ; ne pas ouvrir les écrans de credentials ni la configuration ngrok contenant l'authtoken.

Les commandes sont à exécuter depuis la racine du dépôt, uniquement le jour de la démonstration. Les commandes ci-dessous lisent l'état existant. Pour l'exploitation et les variables Compose, consulter le [guide DevOps](devops.md).

## 1. Présentation d'AutoLoc — 30 secondes

**À montrer :** la page d'accueil.

**À expliquer :** « AutoLoc est une application de location de véhicules. Le client recherche un véhicule disponible et réserve. Les agents suivent les réservations et les véhicules ; l'administrateur gère aussi les catégories et les rôles. »

## 2. Application Angular — 1 minute

**À montrer :** le catalogue `/vehicules`, les filtres, puis le détail d'un véhicule. Si un compte de démonstration personnel est déjà préparé, montrer le profil et ses réservations sans afficher son mot de passe ni créer de nouvelle réservation.

**À expliquer :** « Angular appelle l'API Spring Boot par `/api`. Le navigateur n'accède jamais directement à PostgreSQL. L'identité est conservée dans une session serveur ; les opérations protégées vérifient le rôle et le jeton CSRF. »

## 3. Conteneurs Docker — 45 secondes

**À montrer :** les trois conteneurs Deploy et leurs ports.

```powershell
docker ps --filter 'label=com.docker.compose.project=autoloc-deploy' --format 'table {{.Names}}\t{{.Status}}\t{{.Ports}}'
```

**À expliquer :** « Nginx sert Angular sur le port hôte 34200. Spring Boot est sur 38081. PostgreSQL communique sur le réseau Docker interne, sans port publié sur Windows. Les environnements Local, CI et Deploy sont séparés. »

## 4. PostgreSQL et persistance — 1 minute

**À montrer :** l'état Healthy, le volume et le catalogue de six véhicules directement en base.

```powershell
docker inspect autoloc-deploy-db-1 --format '{{.State.Health.Status}}'
docker volume inspect autoloc-deploy_postgres_data
docker exec autoloc-deploy-db-1 psql -X -v ON_ERROR_STOP=1 -U autoloc -d autoloc -c 'SELECT COUNT(*) AS categories FROM categorie; SELECT COUNT(*) AS vehicules FROM vehicule; SELECT marque, modele, immatriculation FROM vehicule ORDER BY id;'
```

**À expliquer :** « Le catalogue de référence contient trois catégories et six véhicules. Les données sont stockées dans un volume indépendant du conteneur. Le redéploiement remplace les services applicatifs et conserve ce volume. Le schéma ne se rejoue que sur une base initialement vide. »

Ne pas redémarrer PostgreSQL pendant cette présentation : utiliser les preuves de persistance déjà obtenues et comparer les données actuelles à la fin.

## 5. Tests automatisés — 1 minute

**À montrer :** les résultats JUnit du build #13 : 14 réussites backend, 4 frontend, 5 Selenium et un test PostgreSQL optionnel ignoré. Montrer la classe Selenium ou son rapport pour les cinq scénarios : inscription, connexion, filtre du catalogue, réservation et déconnexion.

**À expliquer :** « JUnit et Mockito vérifient la logique et les échanges HTTP avec des repositories simulés. Vitest teste Angular. Selenium pilote Chrome et teste les parcours sur la pile Docker CI, avec PostgreSQL. Les comptes fictifs sont créés sur la base CI et non sur Deploy. »

Ne pas relancer les tests sur Deploy. Pour une présentation visible de Chrome préparée séparément sur Local, voir le [guide Selenium](../tests-e2e/README.md).

## 6. Jenkinsfile — 1 minute

**À montrer :** la vue des stages du build #13, puis les stages correspondants dans le Jenkinsfile.

**À expliquer :** « Le checkout mémorise le commit. Jenkins vérifie les outils, lance les tests, compile et construit les images. Il démarre une base CI isolée, charge le catalogue, puis exécute Selenium. Après réussite, il publie et déploie les images du commit. Enfin, il publie les rapports et nettoie les conteneurs CI sans supprimer les données Deploy. »

Souligner l'absence de mot de passe dans le fichier, les références Jenkins Credentials et les ports CI 24200/28081 distincts de Deploy.

## 7. GitLab Container Registry — 45 secondes

**À montrer :** les dépôts d'images `backend` et `frontend`, avec le même tag SHA que le commit du build #13. Comparer aux images en cours d'exécution :

```powershell
docker inspect autoloc-deploy-backend-1 autoloc-deploy-frontend-1 --format '{{.Name}} | {{.Config.Image}}'
```

**À expliquer :** « Les images qui ont passé Selenium sont publiées avec le SHA Git. Deploy télécharge ces deux images sans les reconstruire. Ce tag permet de retrouver la version du code utilisée. »

## 8. GitLab Webhook et ngrok — 45 secondes

**À montrer :** la livraison réussie du Push Event correspondant au build #13, en masquant les informations sensibles et l'adresse temporaire. Présenter le flux du [document de validation](validation-webhook.md).

**À expliquer :** « GitLab notifie Jenkins après un push sur main. ngrok transmet le message HTTPS au Jenkins local. La règle de filtrage autorise uniquement la méthode POST sur le chemin du webhook. Le plugin vérifie le secret partagé. Ce tunnel ne publie pas l'application. »

Ne pas afficher le Secret token ou l'authtoken ngrok. Le contrôle public des autres routes reste une vérification de sécurité distincte de la preuve de livraison.

## 9. Build #13 déclenché automatiquement — 45 secondes

**À montrer :** la cause GitLab du build #13, le commit associé, les stages verts, les deux publications d'images, le déploiement validé et `Finished: SUCCESS`.

**À expliquer :** « Ce build résulte d'un véritable push sur main, pas d'un lancement manuel. Il relie la notification GitLab au commit testé, aux images publiées et au déploiement local. »

Ne pas cliquer sur Construire et ne pas effectuer de nouveau push pour cette présentation.

## 10. Vérification finale — 30 secondes

**À montrer :** l'application encore accessible et les nombres de catégories et de véhicules.

```powershell
@(Invoke-RestMethod 'http://localhost:34200/api/categories').Count
@(Invoke-RestMethod 'http://localhost:34200/api/vehicules').Count
```

**À expliquer :** « La chaîne complète a été validée : push, webhook, tests, construction, publication et déploiement. Les trois catégories et six véhicules sont toujours présents après le déploiement. Cette application est déployée localement avec une base persistante. »

La vérification de persistance s'appuie sur le déploiement déjà réalisé et l'état actuel ; aucun nouveau redéploiement n'est déclenché pendant cette démonstration.
