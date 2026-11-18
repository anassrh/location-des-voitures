# Tests Selenium AutoLoc

Ces cinq scénarios utilisent Chrome, Java 21, Maven et l’application Docker Compose locale. Chaque test ouvre sa propre fenêtre de navigateur. Les scénarios qui nécessitent un compte en créent un via le formulaire public.

Depuis la racine du dépôt, vérifiez que le frontend du projet `autoloc-local` est publié sur `14200`, que le backend utilise `jdbc:postgresql://db:5432/autoloc` et que le catalogue contient les six véhicules de `db/seed.sql`.

```powershell
docker compose -p autoloc-local ps
docker compose -p autoloc-local exec -T backend printenv DB_URL
mvn -version
mvn -f tests-e2e/pom.xml test
```

L’exécution se fait sans fenêtre par défaut. Pour la suivre dans Chrome, utilisez cette commande.

```powershell
mvn -f tests-e2e/pom.xml "-Dautoloc.headless=false" test
```

L’URL par défaut est `http://localhost:14200`. Pour une pile Compose locale publiée sur un autre port, définissez `AUTOLOC_URL` ou passez `-Dautoloc.url=http://localhost:14200`. La propriété Maven a priorité. Les tests acceptent uniquement une origine HTTP sur `localhost` ou `127.0.0.1` avec un port explicite différent de `4200`.

Selenium Manager détecte Chrome et récupère ChromeDriver si nécessaire. Le premier lancement peut nécessiter un accès réseau. Les rapports JUnit sont produits dans `tests-e2e/target/surefire-reports/`. Les échecs pendant un scénario prennent une capture dans `tests-e2e/target/screenshots/` si le navigateur est actif.

La réservation est annulée par l’interface après vérification pour libérer le créneau. Les comptes fictifs et l’historique de réservation restent dans la base locale.

Pour Jenkins, utiliser un agent disposant de Java 21, Maven et Chrome, avec la pile Compose locale accessible depuis cet agent. Exécuter la commande Maven en mode headless et publier `tests-e2e/target/surefire-reports/TEST-*.xml` avec l’étape JUnit. Archiver `tests-e2e/target/screenshots/*.png` en cas d’échec.
