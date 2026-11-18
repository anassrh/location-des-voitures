package com.locationvoitures.service;

import com.locationvoitures.model.Categorie;

import java.util.List;

public interface CategorieService {

    List<Categorie> getAllCategories();

    Categorie getCategorieById(Long id);

    Categorie ajouterCategorie(Categorie categorie);

    Categorie modifierCategorie(Long id, Categorie categorie);

    void supprimerCategorie(Long id);
}
