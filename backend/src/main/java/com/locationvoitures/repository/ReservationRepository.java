package com.locationvoitures.repository;

import com.locationvoitures.model.Reservation;
import com.locationvoitures.model.StatutReservation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    List<Reservation> findByClient_Id(Long clientId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Reservation r where r.id = :id")
    Optional<Reservation> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            select case when count(r) > 0 then true else false end
            from Reservation r
            where r.vehicule.id = :vehiculeId
              and r.statut in :statuts
              and r.dateDebut < :dateFin
              and r.dateFin > :dateDebut
            """)
    boolean existsChevauchement(
            @Param("vehiculeId") Long vehiculeId,
            @Param("dateDebut") LocalDate dateDebut,
            @Param("dateFin") LocalDate dateFin,
            @Param("statuts") Collection<StatutReservation> statuts
    );
}
