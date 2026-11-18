package com.locationvoitures.controller;

import com.locationvoitures.model.Categorie;
import com.locationvoitures.service.CategorieService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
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

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/categories")
public class CategorieController {

    private final CategorieService categorieService;

    public CategorieController(CategorieService categorieService) {
        this.categorieService = categorieService;
    }

    @GetMapping
    public List<Categorie> getAllCategories() {
        return categorieService.getAllCategories();
    }

    @GetMapping("/{id}")
    public Categorie getCategorieById(@PathVariable Long id) {
        return categorieService.getCategorieById(id);
    }

    @PostMapping
    public ResponseEntity<Categorie> ajouterCategorie(@Valid @RequestBody CategorieRequete requete) {
        Categorie categorie = categorieService.ajouterCategorie(
                new Categorie(requete.nom(), requete.tarifJournalier()));
        URI emplacement = URI.create("/api/categories/" + categorie.getId());
        return ResponseEntity.created(emplacement).body(categorie);
    }

    @PutMapping("/{id}")
    public Categorie modifierCategorie(@PathVariable Long id, @Valid @RequestBody CategorieRequete requete) {
        return categorieService.modifierCategorie(id, new Categorie(requete.nom(), requete.tarifJournalier()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> supprimerCategorie(@PathVariable Long id) {
        categorieService.supprimerCategorie(id);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ProblemDetail categorieIntrouvable(NoSuchElementException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail conflitDeDonnees() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "Le nom de la catégorie doit être unique et une catégorie liée à des véhicules ne peut pas être supprimée.");
    }

    public record CategorieRequete(
            @NotBlank @Size(max = 100) String nom,
            @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal tarifJournalier
    ) {
    }
}
