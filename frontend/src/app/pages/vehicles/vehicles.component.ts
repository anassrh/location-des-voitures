import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { finalize, forkJoin } from 'rxjs';
import { VehicleCardComponent } from '../../components/vehicle-card/vehicle-card.component';
import { Categorie, Periode, Vehicule } from '../../models/models';
import { dateAujourdhui, messageErreur, periodeValide } from '../../models/affichage';
import { CategoryService } from '../../services/category.service';
import { VehicleService } from '../../services/vehicle.service';

@Component({
  imports: [FormsModule, VehicleCardComponent],
  templateUrl: './vehicles.component.html',
  styleUrl: './vehicles.component.css'
})
export class VehiclesComponent implements OnInit {
  vehicules: Vehicule[] = [];
  categories: Categorie[] = [];
  recherche = '';
  categorieId: number | null = null;
  prixMax: number | null = null;
  dateDebut = '';
  dateFin = '';
  periode: Periode | null = null;
  chargement = false;
  erreur = '';
  readonly aujourdHui = dateAujourdhui();

  constructor(private vehiculesApi: VehicleService, private categoriesApi: CategoryService, private route: ActivatedRoute) {}

  ngOnInit() {
    this.dateDebut = this.route.snapshot.queryParamMap.get('dateDebut') || '';
    this.dateFin = this.route.snapshot.queryParamMap.get('dateFin') || '';
    this.rechercher();
  }

  categorie(id: number) { return this.categories.find(categorie => categorie.id === id); }

  get resultats() {
    const texte = this.recherche.trim().toLocaleLowerCase('fr');
    return this.vehicules.filter(vehicule => {
      const tarif = this.categorie(vehicule.categorieId)?.tarifJournalier;
      return (vehicule.marque + ' ' + vehicule.modele).toLocaleLowerCase('fr').includes(texte)
        && (this.categorieId === null || vehicule.categorieId === this.categorieId)
        && (this.prixMax === null || (tarif !== undefined && tarif <= this.prixMax));
    });
  }

  rechercher() {
    if (this.chargement) return;
    this.erreur = '';
    const { dateDebut, dateFin } = this;
    if ((dateDebut || dateFin) && !periodeValide(dateDebut, dateFin)) {
      this.erreur = 'Renseignez une période valide avec un retour après le départ.';
      return;
    }

    const periode = dateDebut && dateFin ? { dateDebut, dateFin } : null;
    const vehicules = periode ? this.vehiculesApi.disponibles(dateDebut, dateFin) : this.vehiculesApi.liste();
    this.chargement = true;
    forkJoin({ vehicules, categories: this.categoriesApi.liste() }).pipe(finalize(() => this.chargement = false)).subscribe({
      next: donnees => {
        this.vehicules = donnees.vehicules;
        this.categories = donnees.categories;
        this.periode = periode;
      },
      error: erreur => { this.vehicules = []; this.periode = null; this.erreur = messageErreur(erreur); }
    });
  }

  reinitialiser() {
    this.recherche = '';
    this.categorieId = null;
    this.prixMax = null;
    this.dateDebut = '';
    this.dateFin = '';
    this.rechercher();
  }
}
