package com.locationvoitures.repository;

import com.locationvoitures.model.Vehicule;
import com.locationvoitures.model.StatutVehicule;
import com.locationvoitures.model.StatutReservation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.List;
import java.util.Collection;
import java.time.LocalDate;

public interface VehiculeRepository extends JpaRepository<Vehicule, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Vehicule v where v.id = :id")
    Optional<Vehicule> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            select v from Vehicule v
            where v.statut in :statutsVehicule
              and not exists (
                  select r.id from Reservation r
                  where r.vehicule = v and r.statut in :statutsBloquants
                    and r.dateDebut < :dateFin and r.dateFin > :dateDebut
              )
            """)
    List<Vehicule> findDisponibles(
            @Param("dateDebut") LocalDate dateDebut,
            @Param("dateFin") LocalDate dateFin,
            @Param("statutsVehicule") Collection<StatutVehicule> statutsVehicule,
            @Param("statutsBloquants") Collection<StatutReservation> statutsBloquants
    );
}
