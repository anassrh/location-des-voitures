# Tests unitaires AutoLoc

Depuis la racine du projet, avec Java 21 actif, exécuter dans PowerShell les commandes suivantes.

```powershell
$env:AUTOLOC_TEST_POSTGRES = 'false'
mvn -f backend/pom.xml test
```

Cette commande exécute les tests unitaires du service de réservation et les tests HTTP avec Spring Boot et repositories simulés. Le test PostgreSQL reste désactivé. Pour lancer uniquement les tests unitaires Java, ajouter `"-Dtest=ReservationServiceTest"` à la commande Maven, avant `test`.

Avec Node.js 24 actif, exécuter depuis la racine les commandes suivantes.

```powershell
Push-Location frontend
npm ci
npm test
Pop-Location
```

Angular lance Vitest une seule fois avec jsdom. Le client HTTP de test fournit les réponses simulées.

| Suite | Rapport XML pour Jenkins |
|---|---|
| Backend | `backend/target/surefire-reports/TEST-*.xml` |
| Frontend | `frontend/test-results/junit.xml` |

Sur l’agent Jenkins, exécuter ces commandes dans des étapes distinctes et publier chaque rapport avec l’étape JUnit, y compris en cas d’échec. Les suites fonctionnent sans serveur applicatif ni compte personnel.
