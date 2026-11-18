package com.locationvoitures.controller;

import com.locationvoitures.service.UtilisateurService;
import com.locationvoitures.service.UtilisateurService.ModificationProfil;
import com.locationvoitures.service.UtilisateurService.ModificationRole;
import com.locationvoitures.service.UtilisateurService.Profil;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/utilisateurs")
public class UtilisateurController {

    private final UtilisateurService utilisateurService;

    public UtilisateurController(UtilisateurService utilisateurService) {
        this.utilisateurService = utilisateurService;
    }

    @GetMapping("/me")
    public Profil getProfil(Principal principal) {
        return utilisateurService.getProfil(principal.getName());
    }

    @PutMapping("/me")
    public Profil modifierProfil(Principal principal, @Valid @RequestBody ModificationProfil modification) {
        return utilisateurService.modifierProfil(principal.getName(), modification);
    }

    @GetMapping
    public List<Profil> getAllUtilisateurs() {
        return utilisateurService.getAllUtilisateurs();
    }

    @GetMapping("/{id}")
    public Profil getUtilisateurById(@PathVariable @Positive Long id) {
        return utilisateurService.getUtilisateurById(id);
    }

    @PutMapping("/{id}/role")
    public Profil modifierRole(Principal principal, @PathVariable @Positive Long id,
                               @Valid @RequestBody ModificationRole modification) {
        return utilisateurService.modifierRole(principal.getName(), id, modification.role());
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ProblemDetail utilisateurIntrouvable(NoSuchElementException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail modificationInvalide(IllegalArgumentException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }
}
