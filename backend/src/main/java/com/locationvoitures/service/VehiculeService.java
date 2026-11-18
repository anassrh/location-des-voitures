package com.locationvoitures.service;

import com.locationvoitures.model.StatutVehicule;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.util.List;

public interface VehiculeService {

    List<VehiculeDetails> getAllVehicules();

    VehiculeDetails getVehiculeById(Long id);

    VehiculeDetails ajouterVehicule(DonneesVehicule donnees);

    VehiculeDetails modifierVehicule(Long id, DonneesVehicule donnees);

    void supprimerVehicule(Long id);

    record DonneesVehicule(
            @NotBlank @Size(max = 100) String marque,
            @NotBlank @Size(max = 100) String modele,
            @NotBlank @Size(max = 30) String immatriculation,
            @NotNull @Positive Integer annee,
            @NotNull @PositiveOrZero Integer kilometrage,
            String photo,
            @NotNull StatutVehicule statut,
            @NotNull @Positive Long categorieId
    ) {
    }

    record VehiculeDetails(
            Long id,
            String marque,
            String modele,
            String immatriculation,
            Integer annee,
            Integer kilometrage,
            String photo,
            StatutVehicule statut,
            Long categorieId
    ) {
    }
}
