package com.locationvoitures.service.impl;

import com.locationvoitures.model.HistoriqueEtatReservation;
import com.locationvoitures.model.Reservation;
import com.locationvoitures.model.StatutReservation;
import com.locationvoitures.model.StatutVehicule;
import com.locationvoitures.model.Utilisateur;
import com.locationvoitures.model.Vehicule;
import com.locationvoitures.repository.HistoriqueEtatReservationRepository;
import com.locationvoitures.repository.ReservationRepository;
import com.locationvoitures.repository.UtilisateurRepository;
import com.locationvoitures.repository.VehiculeRepository;
import com.locationvoitures.service.ReservationService;
import com.locationvoitures.service.VehiculeService.VehiculeDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class ReservationServiceImpl implements ReservationService {

    private static final Set<StatutReservation> STATUTS_BLOQUANTS = Set.of(
            StatutReservation.EN_ATTENTE, StatutReservation.CONFIRMEE, StatutReservation.EN_COURS);
    private static final Set<StatutVehicule> STATUTS_RESERVABLES = Set.of(
            StatutVehicule.DISPONIBLE, StatutVehicule.LOUE);
    private static final BigDecimal PRIX_TOTAL_MAX = new BigDecimal("9999999999.99");

    private final ReservationRepository reservations;
    private final VehiculeRepository vehicules;
    private final UtilisateurRepository utilisateurs;
    private final HistoriqueEtatReservationRepository historiques;

    public ReservationServiceImpl(ReservationRepository reservations, VehiculeRepository vehicules,
                                  UtilisateurRepository utilisateurs, HistoriqueEtatReservationRepository historiques) {
        this.reservations = reservations;
        this.vehicules = vehicules;
        this.utilisateurs = utilisateurs;
        this.historiques = historiques;
    }

    @Override
    @Transactional
    public ReservationDetails creer(String email, CreationReservation demande) {
        verifierPeriode(demande.dateDebut(), demande.dateFin());
        Utilisateur client = trouverClient(email);
        Vehicule vehicule = vehicules.findByIdForUpdate(demande.vehiculeId())
                .orElseThrow(() -> new NoSuchElementException("Véhicule introuvable."));
        if (!STATUTS_RESERVABLES.contains(vehicule.getStatut())
                || reservations.existsChevauchement(vehicule.getId(), demande.dateDebut(), demande.dateFin(),
                        STATUTS_BLOQUANTS)) {
            throw new ConflitReservationException("Le véhicule est indisponible sur cette période.");
        }

        long jours = ChronoUnit.DAYS.between(demande.dateDebut(), demande.dateFin());
        BigDecimal tarif = vehicule.getCategorie().getTarifJournalier();
        BigDecimal total = tarif.multiply(BigDecimal.valueOf(jours));
        if (total.signum() <= 0 || total.compareTo(PRIX_TOTAL_MAX) > 0) {
            throw new IllegalArgumentException("Le prix total est hors des limites autorisées.");
        }

        Reservation reservation = new Reservation(demande.dateDebut(), demande.dateFin(), tarif, total,
                StatutReservation.EN_ATTENTE, client, vehicule);
        return enregistrer(reservation);
    }

    @Override
    public List<ReservationDetails> getMesReservations(String email) {
        return reservations.findByClient_Id(trouverClient(email).getId()).stream().map(this::versDetails).toList();
    }

    @Override
    @Transactional
    public ReservationDetails annuler(String email, Long id) {
        Reservation reservation = trouverReservationPourModification(id);
        if (!reservation.getClient().getEmail().equals(email)) {
            throw new NoSuchElementException("Réservation introuvable.");
        }
        if (reservation.getStatut() != StatutReservation.EN_ATTENTE
                && reservation.getStatut() != StatutReservation.CONFIRMEE) {
            throw new ConflitReservationException("Cette réservation ne peut plus être annulée.");
        }
        reservation.setStatut(StatutReservation.ANNULEE);
        return enregistrer(reservation);
    }

    @Override
    public List<ReservationDetails> getAllReservations() {
        return reservations.findAll().stream().map(this::versDetails).toList();
    }

    @Override
    @Transactional
    public ReservationDetails modifierStatut(Long id, StatutReservation statut) {
        Reservation reservation = trouverReservationPourModification(id);
        StatutReservation suivant = switch (reservation.getStatut()) {
            case EN_ATTENTE -> StatutReservation.CONFIRMEE;
            case CONFIRMEE -> StatutReservation.EN_COURS;
            case EN_COURS -> StatutReservation.TERMINEE;
            case TERMINEE, ANNULEE -> null;
        };
        if (suivant == null || suivant != statut) {
            throw new ConflitReservationException("Cette transition de statut est interdite.");
        }
        reservation.setStatut(statut);
        return enregistrer(reservation);
    }

    @Override
    public List<VehiculeDetails> getVehiculesDisponibles(LocalDate dateDebut, LocalDate dateFin) {
        verifierPeriode(dateDebut, dateFin);
        return vehicules.findDisponibles(dateDebut, dateFin, STATUTS_RESERVABLES, STATUTS_BLOQUANTS)
                .stream()
                .map(vehicule -> new VehiculeDetails(
                        vehicule.getId(), vehicule.getMarque(), vehicule.getModele(), vehicule.getImmatriculation(),
                        vehicule.getAnnee(), vehicule.getKilometrage(), vehicule.getPhoto(), vehicule.getStatut(),
                        vehicule.getCategorie().getId()))
                .toList();
    }

    private void verifierPeriode(LocalDate dateDebut, LocalDate dateFin) {
        if (!dateFin.isAfter(dateDebut) || dateDebut.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("La période doit commencer aujourd’hui ou plus tard et se terminer après le début.");
        }
    }

    private Utilisateur trouverClient(String email) {
        return utilisateurs.findByEmail(email)
                .orElseThrow(() -> new NoSuchElementException("Client introuvable."));
    }

    private Reservation trouverReservationPourModification(Long id) {
        return reservations.findByIdForUpdate(id)
                .orElseThrow(() -> new NoSuchElementException("Réservation introuvable."));
    }

    private ReservationDetails enregistrer(Reservation reservation) {
        Reservation sauvegardee = reservations.save(reservation);
        historiques.save(new HistoriqueEtatReservation(sauvegardee.getStatut(), LocalDateTime.now(), sauvegardee));
        return versDetails(sauvegardee);
    }

    private ReservationDetails versDetails(Reservation reservation) {
        return new ReservationDetails(reservation.getId(), reservation.getClient().getId(),
                reservation.getVehicule().getId(), reservation.getDateDebut(), reservation.getDateFin(),
                reservation.getPrixJournalierApplique(), reservation.getPrixTotal(), reservation.getStatut());
    }
}
