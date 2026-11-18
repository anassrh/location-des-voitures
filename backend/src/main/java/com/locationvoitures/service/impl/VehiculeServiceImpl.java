package com.locationvoitures.service.impl;

import com.locationvoitures.model.Categorie;
import com.locationvoitures.model.Vehicule;
import com.locationvoitures.repository.CategorieRepository;
import com.locationvoitures.repository.VehiculeRepository;
import com.locationvoitures.service.VehiculeService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;

@Service
@Transactional
public class VehiculeServiceImpl implements VehiculeService {

    private final VehiculeRepository vehiculeRepository;
    private final CategorieRepository categorieRepository;

    public VehiculeServiceImpl(VehiculeRepository vehiculeRepository, CategorieRepository categorieRepository) {
        this.vehiculeRepository = vehiculeRepository;
        this.categorieRepository = categorieRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehiculeDetails> getAllVehicules() {
        return vehiculeRepository.findAll().stream().map(this::versDetails).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public VehiculeDetails getVehiculeById(Long id) {
        return versDetails(trouverVehicule(id));
    }

    @Override
    public VehiculeDetails ajouterVehicule(DonneesVehicule donnees) {
        return enregistrerVehicule(new Vehicule(), donnees);
    }

    @Override
    public VehiculeDetails modifierVehicule(Long id, DonneesVehicule donnees) {
        return enregistrerVehicule(trouverVehicule(id), donnees);
    }

    @Override
    public void supprimerVehicule(Long id) {
        vehiculeRepository.delete(trouverVehicule(id));
    }

    private Vehicule trouverVehicule(Long id) {
        return vehiculeRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Véhicule introuvable : " + id));
    }

    private VehiculeDetails enregistrerVehicule(Vehicule vehicule, DonneesVehicule donnees) {
        Categorie categorie = categorieRepository.findById(donnees.categorieId())
                .orElseThrow(() -> new NoSuchElementException("Catégorie introuvable : " + donnees.categorieId()));

        vehicule.setMarque(donnees.marque());
        vehicule.setModele(donnees.modele());
        vehicule.setImmatriculation(donnees.immatriculation().strip().toUpperCase(Locale.ROOT));
        vehicule.setAnnee(donnees.annee());
        vehicule.setKilometrage(donnees.kilometrage());
        vehicule.setPhoto(donnees.photo());
        vehicule.setStatut(donnees.statut());
        vehicule.setCategorie(categorie);
        return versDetails(vehiculeRepository.save(vehicule));
    }

    private VehiculeDetails versDetails(Vehicule vehicule) {
        return new VehiculeDetails(
                vehicule.getId(), vehicule.getMarque(), vehicule.getModele(), vehicule.getImmatriculation(),
                vehicule.getAnnee(), vehicule.getKilometrage(), vehicule.getPhoto(), vehicule.getStatut(),
                vehicule.getCategorie().getId()
        );
    }
}
