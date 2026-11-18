package com.locationvoitures.service.impl;

import com.locationvoitures.model.Categorie;
import com.locationvoitures.repository.CategorieRepository;
import com.locationvoitures.service.CategorieService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;

@Service
public class CategorieServiceImpl implements CategorieService {

    private final CategorieRepository categorieRepository;

    public CategorieServiceImpl(CategorieRepository categorieRepository) {
        this.categorieRepository = categorieRepository;
    }

    @Override
    public List<Categorie> getAllCategories() {
        return categorieRepository.findAll();
    }

    @Override
    public Categorie getCategorieById(Long id) {
        return categorieRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Catégorie introuvable : " + id));
    }

    @Override
    public Categorie ajouterCategorie(Categorie categorie) {
        Categorie nouvelleCategorie = new Categorie(categorie.getNom(), categorie.getTarifJournalier());
        return categorieRepository.save(nouvelleCategorie);
    }

    @Override
    @Transactional
    public Categorie modifierCategorie(Long id, Categorie categorie) {
        Categorie categorieExistante = getCategorieById(id);
        categorieExistante.setNom(categorie.getNom());
        categorieExistante.setTarifJournalier(categorie.getTarifJournalier());
        return categorieRepository.save(categorieExistante);
    }

    @Override
    @Transactional
    public void supprimerCategorie(Long id) {
        Categorie categorie = getCategorieById(id);
        categorieRepository.delete(categorie);
    }
}
