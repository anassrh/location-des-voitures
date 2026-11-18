package com.locationvoitures.service;

import com.locationvoitures.model.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public interface UtilisateurService {

    Profil getProfil(String email);

    Profil modifierProfil(String email, ModificationProfil modification);

    List<Profil> getAllUtilisateurs();

    Profil getUtilisateurById(Long id);

    Profil modifierRole(String emailAdministrateur, Long id, Role role);

    record Profil(Long id, String nom, String prenom, String email, Role role) {
    }

    record ModificationProfil(
            @NotBlank @Size(max = 100) String nom,
            @NotBlank @Size(max = 100) String prenom
    ) {
    }

    record ModificationRole(@NotNull Role role) {
    }
}
