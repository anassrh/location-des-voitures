package com.locationvoitures.controller;

import com.locationvoitures.model.StatutReservation;
import com.locationvoitures.service.ReservationService;
import com.locationvoitures.service.ReservationService.ConflitReservationException;
import com.locationvoitures.service.ReservationService.CreationReservation;
import com.locationvoitures.service.ReservationService.ReservationDetails;
import com.locationvoitures.service.VehiculeService.VehiculeDetails;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @PostMapping("/reservations")
    public ResponseEntity<ReservationDetails> creer(Principal principal, @Valid @RequestBody CreationReservation demande) {
        return ResponseEntity.status(HttpStatus.CREATED).body(reservationService.creer(principal.getName(), demande));
    }

    @GetMapping("/reservations/me")
    public List<ReservationDetails> getMesReservations(Principal principal) {
        return reservationService.getMesReservations(principal.getName());
    }

    @PutMapping("/reservations/{id}/annuler")
    public ReservationDetails annuler(Principal principal, @PathVariable @Positive Long id) {
        return reservationService.annuler(principal.getName(), id);
    }

    @GetMapping("/reservations")
    public List<ReservationDetails> getAllReservations() {
        return reservationService.getAllReservations();
    }

    @PutMapping("/reservations/{id}/statut")
    public ReservationDetails modifierStatut(@PathVariable @Positive Long id,
                                             @Valid @RequestBody ModificationStatut modification) {
        return reservationService.modifierStatut(id, modification.statut());
    }

    @GetMapping("/vehicules/disponibles")
    public List<VehiculeDetails> getVehiculesDisponibles(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateDebut,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFin) {
        return reservationService.getVehiculesDisponibles(dateDebut, dateFin);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail demandeInvalide(IllegalArgumentException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ProblemDetail ressourceIntrouvable(NoSuchElementException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(ConflitReservationException.class)
    public ProblemDetail conflit(ConflitReservationException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());
    }

    public record ModificationStatut(@NotNull StatutReservation statut) {
    }
}
