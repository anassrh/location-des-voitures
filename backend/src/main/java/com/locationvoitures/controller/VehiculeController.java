package com.locationvoitures.controller;

import com.locationvoitures.service.VehiculeService;
import com.locationvoitures.service.VehiculeService.DonneesVehicule;
import com.locationvoitures.service.VehiculeService.VehiculeDetails;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/vehicules")
public class VehiculeController {

    private final VehiculeService vehiculeService;

    public VehiculeController(VehiculeService vehiculeService) {
        this.vehiculeService = vehiculeService;
    }

    @GetMapping
    public List<VehiculeDetails> getAllVehicules() {
        return vehiculeService.getAllVehicules();
    }

    @GetMapping("/{id}")
    public VehiculeDetails getVehiculeById(@PathVariable Long id) {
        return vehiculeService.getVehiculeById(id);
    }

    @PostMapping
    public ResponseEntity<VehiculeDetails> ajouterVehicule(@Valid @RequestBody DonneesVehicule donnees) {
        VehiculeDetails vehicule = vehiculeService.ajouterVehicule(donnees);
        URI emplacement = URI.create("/api/vehicules/" + vehicule.id());
        return ResponseEntity.created(emplacement).body(vehicule);
    }

    @PutMapping("/{id}")
    public VehiculeDetails modifierVehicule(@PathVariable Long id, @Valid @RequestBody DonneesVehicule donnees) {
        return vehiculeService.modifierVehicule(id, donnees);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> supprimerVehicule(@PathVariable Long id) {
        vehiculeService.supprimerVehicule(id);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ProblemDetail ressourceIntrouvable(NoSuchElementException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail conflitDeDonnees() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "L’opération est incompatible avec les données existantes du véhicule ou ses relations.");
    }
}
