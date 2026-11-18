package com.locationvoitures.service.impl;

import com.locationvoitures.model.Role;
import com.locationvoitures.model.Utilisateur;
import com.locationvoitures.repository.UtilisateurRepository;
import com.locationvoitures.service.UtilisateurService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;

@Service
public class UtilisateurServiceImpl implements UtilisateurService {

    private final UtilisateurRepository utilisateurRepository;

    public UtilisateurServiceImpl(UtilisateurRepository utilisateurRepository) {
        this.utilisateurRepository = utilisateurRepository;
    }

    @Override
    public Profil getProfil(String email) {
        Utilisateur utilisateur = utilisateurRepository.findByEmail(email)
                .orElseThrow(() -> new NoSuchElementException("Profil introuvable."));
        return versProfil(utilisateur);
    }

    @Override
    @Transactional
    public Profil modifierProfil(String email, ModificationProfil modification) {
        Utilisateur utilisateur = utilisateurRepository.findByEmailForUpdate(email)
                .orElseThrow(() -> new NoSuchElementException("Profil introuvable."));
        utilisateur.setNom(modification.nom());
        utilisateur.setPrenom(modification.prenom());
        return versProfil(utilisateurRepository.save(utilisateur));
    }

    @Override
    public List<Profil> getAllUtilisateurs() {
        return utilisateurRepository.findAll().stream().map(this::versProfil).toList();
    }

    @Override
    public Profil getUtilisateurById(Long id) {
        Utilisateur utilisateur = utilisateurRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Utilisateur introuvable : " + id));
        return versProfil(utilisateur);
    }

    @Override
    @Transactional
    public Profil modifierRole(String emailAdministrateur, Long id, Role role) {
        List<Utilisateur> administrateurs = utilisateurRepository.findAllByRoleOrderByIdAsc(Role.ADMIN);
        boolean estAdministrateur = administrateurs.stream()
                .anyMatch(utilisateur -> utilisateur.getEmail().equals(emailAdministrateur));
        if (!estAdministrateur) {
            throw new AccessDeniedException("Cette opération est réservée aux administrateurs.");
        }

        Utilisateur utilisateur = utilisateurRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new NoSuchElementException("Utilisateur introuvable : " + id));
        if (utilisateur.getRole() == Role.ADMIN && role != Role.ADMIN && administrateurs.size() == 1) {
            throw new IllegalArgumentException("Le dernier administrateur doit conserver son rôle.");
        }

        utilisateur.setRole(role);
        return versProfil(utilisateurRepository.save(utilisateur));
    }

    private Profil versProfil(Utilisateur utilisateur) {
        return new Profil(utilisateur.getId(), utilisateur.getNom(), utilisateur.getPrenom(),
                utilisateur.getEmail(), utilisateur.getRole());
    }
}
