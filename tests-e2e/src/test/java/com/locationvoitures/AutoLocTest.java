package com.locationvoitures;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.AfterTestExecutionCallback;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.openqa.selenium.By;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.openqa.selenium.support.ui.ExpectedConditions.*;

class AutoLocTest {
    private static final By MODELES = By.cssSelector("app-vehicle-card h3");
    private static final By RESERVATIONS = By.cssSelector("article.reservation");
    private ChromeDriver navigateur;
    private WebDriverWait attente;
    private String base;

    @RegisterExtension
    final AfterTestExecutionCallback captureEchec = contexte -> {
        if (navigateur == null || contexte.getExecutionException().isEmpty()) return;
        try {
            Path dossier = Files.createDirectories(Path.of("target", "screenshots"));
            Files.write(dossier.resolve(contexte.getRequiredTestMethod().getName() + ".png"),
                    navigateur.getScreenshotAs(OutputType.BYTES));
        } catch (Exception erreur) {
            contexte.getExecutionException().orElseThrow().addSuppressed(erreur);
        }
    };

    @BeforeEach
    void ouvrirNavigateur() {
        URI cible = URI.create(System.getProperty("autoloc.url",
                System.getenv().getOrDefault("AUTOLOC_URL", "http://localhost:14200")));
        if (cible.getHost() == null || !Set.of("localhost", "127.0.0.1").contains(cible.getHost())
                || !"http".equals(cible.getScheme()) || cible.getPort() <= 0 || cible.getPort() == 4200
                || cible.getUserInfo() != null || cible.getQuery() != null || cible.getFragment() != null
                || !Set.of("", "/").contains(cible.getPath())) {
            throw new IllegalArgumentException("Utilisez une origine HTTP locale dédiée à Docker Compose.");
        }
        base = cible.toString().replaceAll("/$", "");
        ChromeOptions options = new ChromeOptions();
        options.addArguments("--window-size=1440,1000");
        if (Boolean.parseBoolean(System.getProperty("autoloc.headless", "true"))) {
            options.addArguments("--headless=new");
        }
        navigateur = new ChromeDriver(options);
        attente = new WebDriverWait(navigateur, Duration.ofSeconds(20));
    }

    @AfterEach
    void fermerNavigateur() {
        if (navigateur != null) navigateur.quit();
    }

    @Test
    void inscriptionClient() {
        navigateur.get(base);
        attente.until(elementToBeClickable(By.cssSelector("nav a[href='/inscription']"))).click();
        inscrire(nouveauCompte());
    }

    @Test
    void connexionClientEtProfil() {
        Compte compte = inscrireEtConnecter();
        attente.until(elementToBeClickable(By.cssSelector("nav a[href='/profil']"))).click();
        attente.until(visibilityOfElementLocated(By.cssSelector(".identite .badge")));
        assertEquals("CLIENT", navigateur.findElement(By.cssSelector(".identite .badge")).getText());
        assertEquals(compte.email(), navigateur.findElement(By.cssSelector("input[readonly]")).getDomProperty("value"));
    }

    @Test
    void rechercheParCategorie() {
        navigateur.get(base + "/vehicules");
        attente.until(numberOfElementsToBe(MODELES, 6));
        Select filtre = new Select(navigateur.findElement(By.name("categorie")));
        filtre.selectByVisibleText("Citadine");
        attente.until(numberOfElementsToBe(MODELES, 2));
        List<String> modeles = navigateur.findElements(MODELES).stream().map(WebElement::getText).sorted().toList();
        assertEquals(List.of("Peugeot 208", "Renault Clio"), modeles);
    }

    @Test
    void reservationVisibleDansEspaceClient() {
        inscrireEtConnecter();
        LocalDate debut = LocalDate.now().plusDays(7);
        LocalDate fin = debut.plusDays(2);
        navigateur.get(base + "/vehicules?dateDebut=" + debut + "&dateFin=" + fin);
        attente.until(textToBePresentInElementLocated(By.cssSelector(".resultats h2"), "Véhicules disponibles"));
        String modele = attente.until(visibilityOfElementLocated(MODELES)).getText();
        attente.until(elementToBeClickable(By.cssSelector("app-vehicle-card .carte-bas a"))).click();
        cliquerBouton("Réserver");
        attente.until(visibilityOfElementLocated(By.cssSelector("p.message.succes[role='status']")));
        String confirmation = navigateur.findElement(By.cssSelector("p.message.succes[role='status']")).getText();
        String numero = confirmation.split(" enregistrée", 2)[0];
        attente.until(elementToBeClickable(By.linkText("Voir mes réservations"))).click();
        WebElement reservation = attente.until(visibilityOfElementLocated(RESERVATIONS));
        try {
            assertEquals(numero, reservation.findElement(By.cssSelector(".surtitre")).getDomProperty("textContent").strip());
            assertEquals(modele, reservation.findElement(By.tagName("h2")).getText());
            assertTrue(reservation.getText().contains(debut.toString()));
            assertTrue(reservation.getText().contains(fin.toString()));
            assertTrue(reservation.getText().contains("En attente"));
        } finally {
            cliquerBouton("Annuler");
            attente.until(alertIsPresent()).accept();
            attente.until(textToBePresentInElementLocated(RESERVATIONS, "Annulée"));
        }
    }

    @Test
    void deconnexionProtegeLeProfil() {
        inscrireEtConnecter();
        cliquerBouton("Déconnexion");
        attente.until(urlToBe(base + "/connexion"));
        attente.until(invisibilityOfElementLocated(By.cssSelector("nav a[href='/profil']")));
        navigateur.get(base + "/profil");
        attente.until(urlContains("/connexion?retour="));
        attente.until(visibilityOfElementLocated(By.name("email")));
    }

    private Compte inscrireEtConnecter() {
        Compte compte = nouveauCompte();
        navigateur.get(base + "/inscription");
        inscrire(compte);
        saisir("email", compte.email());
        saisir("motDePasse", compte.motDePasse());
        cliquerBouton("Se connecter");
        attente.until(urlToBe(base + "/mes-reservations"));
        return compte;
    }

    private void inscrire(Compte compte) {
        saisir("prenom", "Camille");
        saisir("nom", "Test Selenium");
        saisir("email", compte.email());
        saisir("motDePasse", compte.motDePasse());
        cliquerBouton("S’inscrire");
        attente.until(urlContains("/connexion?inscrit="));
        attente.until(textToBePresentInElementLocated(By.cssSelector(".message.succes"),
                "Votre compte est créé."));
    }

    private void saisir(String nom, String valeur) {
        attente.until(visibilityOfElementLocated(By.name(nom))).sendKeys(valeur);
    }

    private void cliquerBouton(String texte) {
        attente.until(elementToBeClickable(By.xpath("//button[normalize-space()='" + texte + "']"))).click();
    }

    private Compte nouveauCompte() {
        return new Compte("e2e-" + UUID.randomUUID() + "@example.test", UUID.randomUUID().toString());
    }

    private record Compte(String email, String motDePasse) {
    }
}
