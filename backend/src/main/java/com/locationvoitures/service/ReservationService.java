package com.locationvoitures.service;

import com.locationvoitures.model.StatutReservation;
import com.locationvoitures.service.VehiculeService.VehiculeDetails;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface ReservationService {

    ReservationDetails creer(String email, CreationReservation demande);

    List<ReservationDetails> getMesReservations(String email);

    ReservationDetails annuler(String email, Long id);

    List<ReservationDetails> getAllReservations();

    ReservationDetails modifierStatut(Long id, StatutReservation statut);

    List<VehiculeDetails> getVehiculesDisponibles(LocalDate dateDebut, LocalDate dateFin);

    record CreationReservation(
            @NotNull @Positive Long vehiculeId,
            @NotNull LocalDate dateDebut,
            @NotNull LocalDate dateFin
    ) {
    }

    record ReservationDetails(
            Long id, Long clientId, Long vehiculeId, LocalDate dateDebut, LocalDate dateFin,
            BigDecimal prixJournalierApplique, BigDecimal prixTotal, StatutReservation statut
    ) {
    }

    class ConflitReservationException extends RuntimeException {
        public ConflitReservationException(String message) {
            super(message);
        }
    }
}
