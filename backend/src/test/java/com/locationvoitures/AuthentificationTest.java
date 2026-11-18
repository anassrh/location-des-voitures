package com.locationvoitures;

import com.locationvoitures.model.Categorie;
import com.locationvoitures.model.Reservation;
import com.locationvoitures.model.Role;
import com.locationvoitures.model.StatutReservation;
import com.locationvoitures.model.StatutVehicule;
import com.locationvoitures.model.Utilisateur;
import com.locationvoitures.model.Vehicule;
import com.locationvoitures.repository.CategorieRepository;
import com.locationvoitures.repository.HistoriqueEtatReservationRepository;
import com.locationvoitures.repository.ReservationRepository;
import com.locationvoitures.repository.UtilisateurRepository;
import com.locationvoitures.repository.VehiculeRepository;
import jakarta.servlet.Filter;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.autoconfigure.exclude=org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration")
class AuthentificationTest {

    private static final String EMAIL = "personne@example.test";
    private static final String MOT_DE_PASSE = "Exemple-123";
    private static final String CONNEXION = """
            {"email":"personne@example.test","motDePasse":"Exemple-123"}
            """;
    private static final String INSCRIPTION = """
            {"nom":"Dupont","prenom":"Camille","email":"PERSONNE@example.test",
             "motDePasse":"Exemple-123","role":"ADMIN"}
            """;
    private static final String CATEGORIE = """
            {"nom":"Citadine","tarifJournalier":35}
            """;

    @Autowired
    private WebApplicationContext contexte;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter filtresSecurite;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private UtilisateurRepository utilisateurs;

    @MockitoBean
    private CategorieRepository categories;

    @MockitoBean
    private VehiculeRepository vehicules;

    @MockitoBean
    private ReservationRepository reservations;

    @MockitoBean
    private HistoriqueEtatReservationRepository historiques;

    private MockMvc mvc;

    @BeforeEach
    void configurerMvc() {
        mvc = MockMvcBuilders.webAppContextSetup(contexte).addFilters(filtresSecurite).build();
    }

    @Test
    void inscriptionForceLeRoleClientEtNeRetournePasLeMotDePasse() throws Exception {
        when(utilisateurs.save(any(Utilisateur.class))).thenAnswer(appel -> {
            Utilisateur utilisateur = appel.getArgument(0);
            assertThat(utilisateur.getEmail()).isEqualTo(EMAIL);
            assertThat(utilisateur.getRole()).isEqualTo(Role.CLIENT);
            assertThat(utilisateur.getMotDePasseHash()).isNotEqualTo(MOT_DE_PASSE);
            assertThat(passwordEncoder.matches(MOT_DE_PASSE, utilisateur.getMotDePasseHash())).isTrue();
            utilisateur.setId(1L);
            return utilisateur;
        });

        Cookie csrf = lireJetonCsrf();
        mvc.perform(post("/api/auth/register").cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue())
                        .contentType("application/json").content(INSCRIPTION))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("CLIENT"))
                .andExpect(jsonPath("$.motDePasse").doesNotExist())
                .andExpect(jsonPath("$.motDePasseHash").doesNotExist());
        verify(utilisateurs).findByEmail(EMAIL);

        when(utilisateurs.findByEmail(EMAIL)).thenReturn(Optional.of(new Utilisateur()));
        mvc.perform(post("/api/auth/register").cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue())
                        .contentType("application/json").content(INSCRIPTION))
                .andExpect(status().isConflict());
    }

    @Test
    void connexionConserveLaSessionEtReserveLesEcrituresAuxAdministrateurs() throws Exception {
        Cookie csrf = lireJetonCsrf();
        mvc.perform(get("/api/vehicules")).andExpect(status().isOk());
        mvc.perform(post("/api/auth/login").contentType("application/json").content(CONNEXION))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/login").cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue())
                        .contentType("application/json").content(CONNEXION))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/categories").cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue())
                        .contentType("application/json").content(CATEGORIE))
                .andExpect(status().isUnauthorized());

        MockHttpSession sessionClient = connecter(Role.CLIENT, csrf);
        csrf = lireJetonCsrf();
        mvc.perform(post("/api/categories").session(sessionClient).cookie(csrf)
                        .header("X-XSRF-TOKEN", csrf.getValue()).contentType("application/json").content(CATEGORIE))
                .andExpect(status().isForbidden());

        MockHttpSession sessionAdmin = connecter(Role.ADMIN, csrf);
        csrf = lireJetonCsrf();
        Categorie categorie = new Categorie("Citadine", new BigDecimal("35"));
        categorie.setId(1L);
        when(categories.save(any(Categorie.class))).thenReturn(categorie);
        mvc.perform(post("/api/categories").session(sessionAdmin).cookie(csrf)
                        .header("X-XSRF-TOKEN", csrf.getValue()).contentType("application/json").content(CATEGORIE))
                .andExpect(status().isCreated());
    }

    @Test
    void profilUtiliseLaSessionEtNePermetPasDeChangerLeRole() throws Exception {
        mvc.perform(get("/api/utilisateurs/me")).andExpect(status().isUnauthorized());
        MockHttpSession session = connecter(Role.CLIENT, lireJetonCsrf());
        mvc.perform(get("/api/utilisateurs/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(EMAIL))
                .andExpect(jsonPath("$.motDePasseHash").doesNotExist());
        mvc.perform(get("/api/utilisateurs").session(session)).andExpect(status().isForbidden());
        mvc.perform(get("/api/utilisateurs/1").session(session)).andExpect(status().isForbidden());

        String modification = """
                {"nom":"Martin","prenom":"Camille","id":99,"role":"ADMIN"}
                """;
        mvc.perform(put("/api/utilisateurs/me").session(session)
                        .contentType("application/json").content(modification))
                .andExpect(status().isForbidden());

        Utilisateur client = new Utilisateur("Dupont", "Camille", EMAIL, "hash-fictif", Role.CLIENT);
        client.setId(1L);
        when(utilisateurs.findByEmailForUpdate(EMAIL)).thenReturn(Optional.of(client));
        when(utilisateurs.save(client)).thenReturn(client);
        Cookie csrf = lireJetonCsrf();
        mvc.perform(put("/api/utilisateurs/me").session(session).cookie(csrf)
                        .header("X-XSRF-TOKEN", csrf.getValue()).contentType("application/json").content(modification))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.nom").value("Martin"))
                .andExpect(jsonPath("$.role").value("CLIENT"))
                .andExpect(jsonPath("$.motDePasseHash").doesNotExist());
    }

    @Test
    void protegeLeDernierAdministrateurEtAppliqueLesChangementsAuxSessionsExistantes() throws Exception {
        MockHttpSession session = connecter(Role.ADMIN, lireJetonCsrf());
        Utilisateur admin = utilisateurs.findByEmail(EMAIL).orElseThrow();
        when(utilisateurs.findAll()).thenReturn(List.of(admin));
        when(utilisateurs.findById(1L)).thenReturn(Optional.of(admin));
        when(utilisateurs.findByIdForUpdate(1L)).thenReturn(Optional.of(admin));
        when(utilisateurs.findAllByRoleOrderByIdAsc(Role.ADMIN)).thenReturn(List.of(admin));
        when(utilisateurs.save(admin)).thenReturn(admin);

        mvc.perform(get("/api/utilisateurs").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].motDePasseHash").doesNotExist());
        mvc.perform(get("/api/utilisateurs/1").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/utilisateurs/99").session(session)).andExpect(status().isNotFound());

        Cookie csrf = lireJetonCsrf();
        String modification = """
                {"role":"AGENT"}
                """;
        mvc.perform(put("/api/utilisateurs/1/role").session(session).cookie(csrf)
                        .header("X-XSRF-TOKEN", csrf.getValue()).contentType("application/json").content(modification))
                .andExpect(status().isBadRequest());

        Utilisateur autreAdmin = new Utilisateur("Martin", "Alex", "admin@example.test", "hash-fictif", Role.ADMIN);
        when(utilisateurs.findAllByRoleOrderByIdAsc(Role.ADMIN)).thenReturn(List.of(admin, autreAdmin));
        mvc.perform(put("/api/utilisateurs/1/role").session(session).cookie(csrf)
                        .header("X-XSRF-TOKEN", csrf.getValue()).contentType("application/json").content(modification))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("AGENT"));
        mvc.perform(get("/api/utilisateurs").session(session)).andExpect(status().isForbidden());
        mvc.perform(post("/api/categories").session(session).cookie(csrf)
                        .header("X-XSRF-TOKEN", csrf.getValue()).contentType("application/json").content(CATEGORIE))
                .andExpect(status().isForbidden());
    }

    @Test
    void clientReserveAuTarifDeLaCategorieEtAnnuleSaReservation() throws Exception {
        MockHttpSession session = connecter(Role.CLIENT, lireJetonCsrf());
        Cookie csrf = lireJetonCsrf();
        Utilisateur client = utilisateurs.findByEmail(EMAIL).orElseThrow();
        Categorie categorie = new Categorie("Citadine", new BigDecimal("35.50"));
        categorie.setId(3L);
        Vehicule vehicule = new Vehicule("Renault", "Clio", "AA-001-AA", 2024, 5000,
                null, StatutVehicule.LOUE, categorie);
        vehicule.setId(2L);
        LocalDate debut = LocalDate.now().plusDays(2);
        LocalDate fin = debut.plusDays(3);
        Set<StatutReservation> statuts = Set.of(
                StatutReservation.EN_ATTENTE, StatutReservation.CONFIRMEE, StatutReservation.EN_COURS);
        when(vehicules.findDisponibles(debut, fin, Set.of(StatutVehicule.DISPONIBLE, StatutVehicule.LOUE), statuts))
                .thenReturn(List.of(vehicule));
        when(vehicules.findByIdForUpdate(2L)).thenReturn(Optional.of(vehicule));
        when(reservations.save(any(Reservation.class))).thenAnswer(appel -> {
            Reservation reservation = appel.getArgument(0);
            reservation.setId(10L);
            return reservation;
        });

        mvc.perform(get("/api/vehicules/disponibles")
                        .param("dateDebut", debut.toString()).param("dateFin", fin.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(2));
        String demande = """
                {"vehiculeId":2,"dateDebut":"%s","dateFin":"%s","clientId":99,"prixTotal":1}
                """.formatted(debut, fin);
        mvc.perform(post("/api/reservations").session(session).cookie(csrf)
                        .header("X-XSRF-TOKEN", csrf.getValue()).contentType("application/json").content(demande))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.clientId").value(1))
                .andExpect(jsonPath("$.prixJournalierApplique").value(35.50))
                .andExpect(jsonPath("$.prixTotal").value(106.50))
                .andExpect(jsonPath("$.statut").value("EN_ATTENTE"));
        verify(historiques).save(argThat(historique -> historique.getStatut() == StatutReservation.EN_ATTENTE));

        when(reservations.existsChevauchement(2L, debut, fin, statuts)).thenReturn(true);
        mvc.perform(post("/api/reservations").session(session).cookie(csrf)
                        .header("X-XSRF-TOKEN", csrf.getValue()).contentType("application/json").content(demande))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/vehicules/disponibles")
                        .param("dateDebut", debut.toString()).param("dateFin", debut.toString()))
                .andExpect(status().isBadRequest());

        Reservation reservation = new Reservation(debut, fin, new BigDecimal("35.50"), new BigDecimal("106.50"),
                StatutReservation.EN_ATTENTE, client, vehicule);
        reservation.setId(10L);
        when(reservations.findByClient_Id(1L)).thenReturn(List.of(reservation));
        when(reservations.findByIdForUpdate(10L)).thenReturn(Optional.of(reservation));
        mvc.perform(get("/api/reservations/me").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(10));
        mvc.perform(get("/api/reservations").session(session)).andExpect(status().isForbidden());

        client.setEmail("autre@example.test");
        mvc.perform(put("/api/reservations/10/annuler").session(session).cookie(csrf)
                        .header("X-XSRF-TOKEN", csrf.getValue()))
                .andExpect(status().isNotFound());
        client.setEmail(EMAIL);
        mvc.perform(put("/api/reservations/10/annuler").session(session).cookie(csrf)
                        .header("X-XSRF-TOKEN", csrf.getValue()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("ANNULEE"));
        verify(historiques).save(argThat(historique -> historique.getStatut() == StatutReservation.ANNULEE));
    }

    @Test
    void agentEtAdminGèrentLesTransitionsDansLOrdre() throws Exception {
        LocalDate debut = LocalDate.now().plusDays(2);
        Utilisateur client = new Utilisateur();
        client.setId(1L);
        Vehicule vehicule = new Vehicule();
        vehicule.setId(2L);
        Reservation reservation = new Reservation(debut, debut.plusDays(3), BigDecimal.TEN, BigDecimal.valueOf(30),
                StatutReservation.EN_ATTENTE, client, vehicule);
        reservation.setId(10L);
        when(reservations.findAll()).thenReturn(List.of(reservation));
        when(reservations.findByIdForUpdate(10L)).thenReturn(Optional.of(reservation));
        when(reservations.save(reservation)).thenReturn(reservation);

        MockHttpSession session = connecter(Role.AGENT, lireJetonCsrf());
        mvc.perform(get("/api/reservations").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(10));
        mvc.perform(get("/api/reservations/me").session(session)).andExpect(status().isForbidden());
        Cookie csrf = lireJetonCsrf();
        mvc.perform(put("/api/reservations/10/statut").session(session).cookie(csrf)
                        .header("X-XSRF-TOKEN", csrf.getValue()).contentType("application/json")
                        .content("{\"statut\":\"EN_COURS\"}"))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/reservations/10/statut").session(session).cookie(csrf)
                        .header("X-XSRF-TOKEN", csrf.getValue()).contentType("application/json")
                        .content("{\"statut\":\"CONFIRMEE\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("CONFIRMEE"));

        MockHttpSession sessionAdmin = connecter(Role.ADMIN, lireJetonCsrf());
        csrf = lireJetonCsrf();
        for (String statut : List.of("EN_COURS", "TERMINEE")) {
            mvc.perform(put("/api/reservations/10/statut").session(sessionAdmin).cookie(csrf)
                            .header("X-XSRF-TOKEN", csrf.getValue()).contentType("application/json")
                            .content("{\"statut\":\"%s\"}".formatted(statut)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value(statut));
        }
        verify(historiques).save(argThat(historique -> historique.getStatut() == StatutReservation.TERMINEE));
    }

    @Test
    void deconnexionInvalideLaSessionEtPermetDeChangerDeCompte() throws Exception {
        MockHttpSession session = connecter(Role.AGENT, lireJetonCsrf());
        Cookie csrf = lireJetonCsrf();
        mvc.perform(post("/api/auth/logout").session(session))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/utilisateurs/me").session(session)).andExpect(status().isOk());

        String ancienneSession = session.getId();
        MvcResult resultat = mvc.perform(post("/api/auth/logout").session(session).cookie(csrf)
                        .header("X-XSRF-TOKEN", csrf.getValue()))
                .andExpect(status().isNoContent())
                .andReturn();
        assertThat(session.isInvalid()).isTrue();
        assertThat(resultat.getResponse().getCookie("JSESSIONID")).isNotNull();
        assertThat(resultat.getResponse().getCookie("JSESSIONID").getMaxAge()).isZero();

        Cookie ancienCookie = new Cookie("JSESSIONID", ancienneSession);
        mvc.perform(get("/api/utilisateurs/me").cookie(ancienCookie)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/reservations").cookie(ancienCookie)).andExpect(status().isUnauthorized());

        String emailAdmin = "admin@example.test";
        Utilisateur admin = new Utilisateur("Martin", "Alex", emailAdmin,
                passwordEncoder.encode(MOT_DE_PASSE), Role.ADMIN);
        admin.setId(2L);
        when(utilisateurs.findByEmail(emailAdmin)).thenReturn(Optional.of(admin));
        Cookie nouveauCsrf = lireJetonCsrf();
        MvcResult reconnexion = mvc.perform(post("/api/auth/login").cookie(nouveauCsrf)
                        .header("X-XSRF-TOKEN", nouveauCsrf.getValue())
                        .contentType("application/json").content(CONNEXION.replace(EMAIL, emailAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andReturn();
        MockHttpSession nouvelleSession = (MockHttpSession) reconnexion.getRequest().getSession(false);
        assertThat(nouvelleSession).isNotNull();
        assertThat(nouvelleSession.getId()).isNotEqualTo(ancienneSession);
        mvc.perform(get("/api/utilisateurs").session(nouvelleSession)).andExpect(status().isOk());
    }

    @Test
    void agentGereLeParcMaisPasLesCategoriesNiLesUtilisateurs() throws Exception {
        MockHttpSession agent = connecter(Role.AGENT, lireJetonCsrf());
        Cookie csrf = lireJetonCsrf();
        Categorie categorie = new Categorie("Citadine", BigDecimal.TEN);
        categorie.setId(1L);
        when(categories.findById(1L)).thenReturn(Optional.of(categorie));
        Vehicule vehicule = new Vehicule("Renault", "Clio", "AA-123-AA", 2024, 5000,
                null, StatutVehicule.DISPONIBLE, categorie);
        vehicule.setId(2L);
        when(vehicules.findById(2L)).thenReturn(Optional.of(vehicule));
        when(vehicules.save(any(Vehicule.class))).thenReturn(vehicule);
        String donnees = """
                {"marque":"Renault","modele":"Clio","immatriculation":"AA-123-AA",
                 "annee":2024,"kilometrage":5000,"statut":"DISPONIBLE","categorieId":1}
                """;

        mvc.perform(post("/api/vehicules").session(agent).cookie(csrf)
                        .header("X-XSRF-TOKEN", csrf.getValue()).contentType("application/json").content(donnees))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/vehicules/2").session(agent)).andExpect(status().isOk());
        mvc.perform(put("/api/vehicules/2").session(agent).cookie(csrf)
                        .header("X-XSRF-TOKEN", csrf.getValue()).contentType("application/json").content(donnees))
                .andExpect(status().isOk());
        mvc.perform(delete("/api/vehicules/2").session(agent).cookie(csrf)
                        .header("X-XSRF-TOKEN", csrf.getValue())).andExpect(status().isNoContent());
        verify(vehicules).delete(vehicule);

        mvc.perform(put("/api/categories/1").session(agent).cookie(csrf)
                        .header("X-XSRF-TOKEN", csrf.getValue()).contentType("application/json").content(CATEGORIE))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/utilisateurs/1/role").session(agent).cookie(csrf)
                        .header("X-XSRF-TOKEN", csrf.getValue()).contentType("application/json")
                        .content("{\"role\":\"ADMIN\"}")).andExpect(status().isForbidden());

        MockHttpSession client = connecter(Role.CLIENT, lireJetonCsrf());
        csrf = lireJetonCsrf();
        mvc.perform(post("/api/vehicules").session(client).cookie(csrf)
                        .header("X-XSRF-TOKEN", csrf.getValue()).contentType("application/json").content(donnees))
                .andExpect(status().isForbidden());
        MockHttpSession admin = connecter(Role.ADMIN, lireJetonCsrf());
        csrf = lireJetonCsrf();
        mvc.perform(post("/api/vehicules").session(admin).cookie(csrf)
                        .header("X-XSRF-TOKEN", csrf.getValue()).contentType("application/json").content(donnees))
                .andExpect(status().isCreated());
        when(categories.save(categorie)).thenReturn(categorie);
        mvc.perform(get("/api/categories/1").session(admin)).andExpect(status().isOk());
        mvc.perform(put("/api/categories/1").session(admin).cookie(csrf)
                        .header("X-XSRF-TOKEN", csrf.getValue()).contentType("application/json").content(CATEGORIE))
                .andExpect(status().isOk()).andExpect(jsonPath("$.tarifJournalier").value(35));
        mvc.perform(delete("/api/categories/1").session(admin).cookie(csrf)
                        .header("X-XSRF-TOKEN", csrf.getValue())).andExpect(status().isNoContent());
    }

    private Cookie lireJetonCsrf() throws Exception {
        Cookie csrf = mvc.perform(get("/api/categories")).andExpect(status().isOk())
                .andReturn().getResponse().getCookie("XSRF-TOKEN");
        assertThat(csrf).isNotNull();
        return csrf;
    }

    @Test
    void alterneDeuxComptesEtRenouvelleLeJetonCsrf() throws Exception {
        String emailAdmin = "admin@example.test";
        Utilisateur client = new Utilisateur("Client", "Camille", EMAIL, passwordEncoder.encode(MOT_DE_PASSE), Role.CLIENT);
        Utilisateur admin = new Utilisateur("Admin", "Alex", emailAdmin, passwordEncoder.encode(MOT_DE_PASSE), Role.ADMIN);
        client.setId(1L);
        admin.setId(2L);
        when(utilisateurs.findByEmail(EMAIL)).thenReturn(Optional.of(client));
        when(utilisateurs.findByEmail(emailAdmin)).thenReturn(Optional.of(admin));

        for (Utilisateur compte : List.of(client, admin, client, admin)) {
            Cookie csrf = mvc.perform(get("/api/auth/csrf")).andExpect(status().isNoContent())
                    .andReturn().getResponse().getCookie("XSRF-TOKEN");
            assertThat(csrf).isNotNull();
            String connexion = CONNEXION.replace(EMAIL, compte.getEmail());
            mvc.perform(post("/api/auth/login").cookie(csrf).header("X-XSRF-TOKEN", "ancien-jeton")
                            .contentType("application/json").content(connexion))
                    .andExpect(status().isForbidden())
                    .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                            .header().string("X-CSRF-Refused", "true"));
            mvc.perform(post("/api/auth/login").cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue())
                            .contentType("application/json").content(connexion.replace(MOT_DE_PASSE, "Mot-incorrect")))
                    .andExpect(status().isUnauthorized());
            MvcResult resultat = mvc.perform(post("/api/auth/login").cookie(csrf)
                            .header("X-XSRF-TOKEN", csrf.getValue()).contentType("application/json").content(connexion))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(compte.getId())).andReturn();
            MockHttpSession session = (MockHttpSession) resultat.getRequest().getSession(false);
            assertThat(session).isNotNull();
            mvc.perform(get("/api/utilisateurs/me").session(session))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.role").value(compte.getRole().name()));
            Cookie nouveauCsrf = mvc.perform(get("/api/auth/csrf").session(session)).andExpect(status().isNoContent())
                    .andReturn().getResponse().getCookie("XSRF-TOKEN");
            assertThat(nouveauCsrf).isNotNull();
            mvc.perform(post("/api/auth/logout").session(session).cookie(nouveauCsrf)
                            .header("X-XSRF-TOKEN", nouveauCsrf.getValue()))
                    .andExpect(status().isNoContent());
            assertThat(session.isInvalid()).isTrue();
            mvc.perform(get("/api/utilisateurs/me").cookie(new Cookie("JSESSIONID", session.getId())))
                    .andExpect(status().isUnauthorized());
        }
    }

    private MockHttpSession connecter(Role role, Cookie csrf) throws Exception {
        Utilisateur utilisateur = new Utilisateur("Dupont", "Camille", EMAIL,
                passwordEncoder.encode(MOT_DE_PASSE), role);
        utilisateur.setId(1L);
        when(utilisateurs.findByEmail(EMAIL)).thenReturn(Optional.of(utilisateur));

        mvc.perform(post("/api/auth/login").cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue())
                        .contentType("application/json").content(CONNEXION.replace(MOT_DE_PASSE, "Mot-incorrect")))
                .andExpect(status().isUnauthorized());

        MvcResult resultat = mvc.perform(post("/api/auth/login").cookie(csrf)
                        .header("X-XSRF-TOKEN", csrf.getValue()).contentType("application/json").content(CONNEXION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value(role.name()))
                .andExpect(jsonPath("$.motDePasse").doesNotExist())
                .andExpect(jsonPath("$.motDePasseHash").doesNotExist())
                .andReturn();
        MockHttpSession session = (MockHttpSession) resultat.getRequest().getSession(false);
        assertThat(session).isNotNull();
        return session;
    }
}
