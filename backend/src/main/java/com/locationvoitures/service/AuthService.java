package com.locationvoitures.service;

import com.locationvoitures.model.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.Authentication;

public interface AuthService {

    Compte inscrire(Inscription inscription);

    ConnexionAuthentifiee connecter(Connexion connexion);

    record Inscription(
            @NotBlank @Size(max = 100) String nom,
            @NotBlank @Size(max = 100) String prenom,
            @NotBlank @Email @Size(max = 255) String email,
            String motDePasse
    ) {
    }

    record Connexion(
            @NotBlank @Email @Size(max = 255) String email,
            String motDePasse
    ) {
    }

    record Compte(Long id, String nom, String prenom, String email, Role role) {
    }

    record ConnexionAuthentifiee(Authentication authentication, Compte compte) {
    }
}
