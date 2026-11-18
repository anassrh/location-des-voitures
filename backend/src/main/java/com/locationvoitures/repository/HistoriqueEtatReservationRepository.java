package com.locationvoitures.repository;

import com.locationvoitures.model.HistoriqueEtatReservation;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HistoriqueEtatReservationRepository extends JpaRepository<HistoriqueEtatReservation, Long> {
}
