package com.locationvoitures;

import com.locationvoitures.model.Categorie;
import com.locationvoitures.model.Role;
import com.locationvoitures.model.StatutVehicule;
import com.locationvoitures.model.Utilisateur;
import com.locationvoitures.model.Vehicule;
import com.locationvoitures.repository.CategorieRepository;
import com.locationvoitures.repository.UtilisateurRepository;
import com.locationvoitures.repository.VehiculeRepository;
import com.locationvoitures.service.ReservationService;
import com.locationvoitures.service.ReservationService.ConflitReservationException;
import com.locationvoitures.service.ReservationService.CreationReservation;
import com.locationvoitures.service.VehiculeService.VehiculeDetails;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "AUTOLOC_TEST_POSTGRES", matches = "true")
class ReservationPostgresTest {

    @Autowired private ReservationService reservations;
    @Autowired private CategorieRepository categories;
    @Autowired private VehiculeRepository vehicules;
    @Autowired private UtilisateurRepository utilisateurs;
    @Autowired private PasswordEncoder motsDePasse;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void uneSeuleReservationConcurrenteEstAcceptee() throws Exception {
        String suffixe = UUID.randomUUID().toString().substring(0, 8);
        String email = "reservation-" + suffixe + "@example.test";
        Categorie categorie = categories.save(new Categorie("Test réservation " + suffixe, new BigDecimal("35.50")));
        try {
            Utilisateur client = utilisateurs.save(new Utilisateur(
                    "Test", "Client", email, motsDePasse.encode(UUID.randomUUID().toString()), Role.CLIENT));
            try {
                Vehicule loue = creerVehicule(categorie, suffixe + "-L", StatutVehicule.LOUE);
                try {
                    verifierDisponibiliteEtConcurrence(categorie, suffixe, email, loue);
                } finally {
                    jdbc.update("""
                            delete from historique_etat_reservation
                            where reservation_id in (select id from reservation where vehicule_id = ?)
                            """, loue.getId());
                    jdbc.update("delete from reservation where vehicule_id = ?", loue.getId());
                    vehicules.deleteById(loue.getId());
                }
            } finally {
                utilisateurs.deleteById(client.getId());
            }
        } finally {
            categories.deleteById(categorie.getId());
        }
    }

    private void verifierDisponibiliteEtConcurrence(Categorie categorie, String suffixe, String email, Vehicule loue)
            throws Exception {
        Vehicule maintenance = creerVehicule(categorie, suffixe + "-M", StatutVehicule.EN_MAINTENANCE);
        try {
            Vehicule horsService = creerVehicule(categorie, suffixe + "-H", StatutVehicule.HORS_SERVICE);
            try {
                LocalDate debut = LocalDate.now().plusDays(7);
                LocalDate fin = debut.plusDays(3);
                assertThat(reservations.getVehiculesDisponibles(debut, fin)).extracting(VehiculeDetails::id)
                        .contains(loue.getId()).doesNotContain(maintenance.getId(), horsService.getId());

                CountDownLatch prets = new CountDownLatch(2);
                CountDownLatch depart = new CountDownLatch(1);
                Callable<Boolean> reserver = () -> {
                    prets.countDown();
                    if (!depart.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Départ non reçu.");
                    try {
                        reservations.creer(email, new CreationReservation(loue.getId(), debut, fin));
                        return true;
                    } catch (ConflitReservationException conflit) {
                        return false;
                    }
                };
                try (var executeur = Executors.newFixedThreadPool(2)) {
                    var premier = executeur.submit(reserver);
                    var second = executeur.submit(reserver);
                    assertThat(prets.await(10, TimeUnit.SECONDS)).isTrue();
                    depart.countDown();
                    assertThat(java.util.List.of(premier.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS)))
                            .containsExactlyInAnyOrder(true, false);
                }

                var enregistrees = reservations.getMesReservations(email);
                assertThat(enregistrees).hasSize(1);
                assertThat(enregistrees.getFirst().prixTotal()).isEqualByComparingTo("106.50");
                assertThat(reservations.getVehiculesDisponibles(debut, fin)).extracting(VehiculeDetails::id)
                        .doesNotContain(loue.getId());
                assertThat(reservations.getVehiculesDisponibles(fin, fin.plusDays(1))).extracting(VehiculeDetails::id)
                        .contains(loue.getId());
                reservations.annuler(email, enregistrees.getFirst().id());
                assertThat(reservations.getVehiculesDisponibles(debut, fin)).extracting(VehiculeDetails::id)
                        .contains(loue.getId());
            } finally {
                vehicules.deleteById(horsService.getId());
            }
        } finally {
            vehicules.deleteById(maintenance.getId());
        }
    }

    private Vehicule creerVehicule(Categorie categorie, String immatriculation, StatutVehicule statut) {
        return vehicules.save(new Vehicule("Test", "Réservation", immatriculation, 2024, 0, null, statut, categorie));
    }
}
