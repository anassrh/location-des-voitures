package com.locationvoitures;

import com.locationvoitures.model.*;
import com.locationvoitures.repository.*;
import com.locationvoitures.service.ReservationService.ConflitReservationException;
import com.locationvoitures.service.ReservationService.CreationReservation;
import com.locationvoitures.service.impl.ReservationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {
    @Mock private ReservationRepository reservations;
    @Mock private VehiculeRepository vehicules;
    @Mock private UtilisateurRepository utilisateurs;
    @Mock private HistoriqueEtatReservationRepository historiques;
    @InjectMocks private ReservationServiceImpl service;

    private final LocalDate debut = LocalDate.now().plusDays(7);
    private final LocalDate fin = debut.plusDays(3);
    private final BigDecimal tarif = new BigDecimal("35.50");
    private final Utilisateur client = new Utilisateur("Test", "Camille", "client@example.test", "hash-fictif", Role.CLIENT);
    private final Vehicule vehicule = new Vehicule();

    @BeforeEach
    void preparerDonnees() {
        client.setId(1L);
        vehicule.setId(2L);
        vehicule.setStatut(StatutVehicule.DISPONIBLE);
        vehicule.setCategorie(new Categorie("Citadine", tarif));
    }

    @Test
    void calculeLePrixPourTroisJoursAuTarifDeLaCategorie() {
        simulerClientEtVehicule();
        when(reservations.save(any(Reservation.class))).thenAnswer(appel -> appel.getArgument(0));

        var resultat = service.creer(client.getEmail(), new CreationReservation(2L, debut, fin));

        assertThat(resultat.prixJournalierApplique()).isEqualByComparingTo("35.50");
        assertThat(resultat.prixTotal()).isEqualByComparingTo("106.50");
    }

    @Test
    void refuseUnChevauchementSansEnregistrer() {
        simulerClientEtVehicule();
        when(reservations.existsChevauchement(2L, debut, fin,
                Set.of(StatutReservation.EN_ATTENTE, StatutReservation.CONFIRMEE, StatutReservation.EN_COURS)))
                .thenReturn(true);

        assertThatThrownBy(() -> service.creer(client.getEmail(), new CreationReservation(2L, debut, fin)))
                .isInstanceOf(ConflitReservationException.class);
        verify(reservations, never()).save(any());
        verifyNoInteractions(historiques);
    }

    @Test
    void creeUneReservationEnAttenteEtSonHistorique() {
        simulerClientEtVehicule();
        when(reservations.save(any(Reservation.class))).thenAnswer(appel -> {
            Reservation reservation = appel.getArgument(0);
            reservation.setId(10L);
            return reservation;
        });

        var resultat = service.creer(client.getEmail(), new CreationReservation(2L, debut, fin));

        assertThat(resultat.id()).isEqualTo(10L);
        assertThat(resultat.clientId()).isEqualTo(1L);
        assertThat(resultat.vehiculeId()).isEqualTo(2L);
        assertThat(resultat.dateDebut()).isEqualTo(debut);
        assertThat(resultat.dateFin()).isEqualTo(fin);
        assertThat(resultat.statut()).isEqualTo(StatutReservation.EN_ATTENTE);
        verify(historiques).save(argThat(etat -> etat.getStatut() == StatutReservation.EN_ATTENTE
                && etat.getReservation().getId().equals(10L)));
    }

    @Test
    void confirmeUneReservationEnAttente() {
        Reservation reservation = reservationEnAttente();
        when(reservations.findByIdForUpdate(10L)).thenReturn(Optional.of(reservation));
        when(reservations.save(reservation)).thenReturn(reservation);

        var resultat = service.modifierStatut(10L, StatutReservation.CONFIRMEE);

        assertThat(resultat.statut()).isEqualTo(StatutReservation.CONFIRMEE);
        verify(reservations).save(reservation);
        verify(historiques).save(argThat(etat -> etat.getStatut() == StatutReservation.CONFIRMEE
                && etat.getReservation() == reservation));
    }

    @Test
    void refuseDePasserDirectementEnCours() {
        Reservation reservation = reservationEnAttente();
        when(reservations.findByIdForUpdate(10L)).thenReturn(Optional.of(reservation));

        assertThatThrownBy(() -> service.modifierStatut(10L, StatutReservation.EN_COURS))
                .isInstanceOf(ConflitReservationException.class);
        assertThat(reservation.getStatut()).isEqualTo(StatutReservation.EN_ATTENTE);
        verify(reservations, never()).save(any());
        verifyNoInteractions(historiques);
    }

    private void simulerClientEtVehicule() {
        when(utilisateurs.findByEmail(client.getEmail())).thenReturn(Optional.of(client));
        when(vehicules.findByIdForUpdate(2L)).thenReturn(Optional.of(vehicule));
    }

    private Reservation reservationEnAttente() {
        Reservation reservation = new Reservation(debut, fin, tarif, new BigDecimal("106.50"),
                StatutReservation.EN_ATTENTE, client, vehicule);
        reservation.setId(10L);
        return reservation;
    }
}
