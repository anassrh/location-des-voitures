package com.locationvoitures.service.impl;

import com.locationvoitures.model.Role;
import com.locationvoitures.model.Utilisateur;
import com.locationvoitures.repository.UtilisateurRepository;
import com.locationvoitures.service.AuthService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
public class AuthServiceImpl implements AuthService {

    private final UtilisateurRepository utilisateurRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;

    public AuthServiceImpl(UtilisateurRepository utilisateurRepository, PasswordEncoder passwordEncoder,
                           AuthenticationManager authenticationManager) {
        this.utilisateurRepository = utilisateurRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
    }

    @Override
    public Compte inscrire(Inscription inscription) {
        String motDePasse = inscription.motDePasse();
        if (motDePasse == null || motDePasse.isBlank() || motDePasse.length() < 8) {
            throw new IllegalArgumentException("Le mot de passe doit contenir au moins 8 caractères.");
        }
        if (depasseLimiteBCrypt(motDePasse)) {
            throw new IllegalArgumentException("Le mot de passe ne doit pas dépasser 72 octets en UTF-8.");
        }

        String email = normaliserEmail(inscription.email());
        if (utilisateurRepository.findByEmail(email).isPresent()) {
            throw new DataIntegrityViolationException("Cet email est déjà utilisé.");
        }

        Utilisateur utilisateur = new Utilisateur(inscription.nom(), inscription.prenom(), email,
                passwordEncoder.encode(motDePasse), Role.CLIENT);
        return versCompte(utilisateurRepository.save(utilisateur));
    }

    @Override
    public ConnexionAuthentifiee connecter(Connexion connexion) {
        String motDePasse = connexion.motDePasse();
        if (motDePasse == null || motDePasse.isBlank() || depasseLimiteBCrypt(motDePasse)) {
            throw new BadCredentialsException("Identifiants incorrects.");
        }

        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(
                        normaliserEmail(connexion.email()), motDePasse));
        Utilisateur utilisateur = utilisateurRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new BadCredentialsException("Identifiants incorrects."));
        return new ConnexionAuthentifiee(authentication, versCompte(utilisateur));
    }

    private boolean depasseLimiteBCrypt(String motDePasse) {
        return motDePasse.length() > 72 || motDePasse.getBytes(StandardCharsets.UTF_8).length > 72;
    }

    private String normaliserEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private Compte versCompte(Utilisateur utilisateur) {
        return new Compte(utilisateur.getId(), utilisateur.getNom(), utilisateur.getPrenom(),
                utilisateur.getEmail(), utilisateur.getRole());
    }
}
