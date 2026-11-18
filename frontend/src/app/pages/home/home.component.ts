import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { VehicleCardComponent } from '../../components/vehicle-card/vehicle-card.component';
import { Categorie, Vehicule } from '../../models/models';
import { dateAujourdhui, messageErreur, periodeValide, remplacerPhoto } from '../../models/affichage';
import { CategoryService } from '../../services/category.service';
import { VehicleService } from '../../services/vehicle.service';

@Component({
  imports: [FormsModule, RouterLink, VehicleCardComponent],
  templateUrl: './home.component.html',
  styleUrl: './home.component.css'
})
export class HomeComponent implements OnInit {
  vehicules: Vehicule[] = [];
  categories: Categorie[] = [];
  dateDebut = '';
  dateFin = '';
  chargement = true;
  erreur = '';
  erreurPeriode = '';
  readonly remplacerPhoto = remplacerPhoto;
  readonly aujourdHui = dateAujourdhui();

  constructor(private vehiculesApi: VehicleService, private categoriesApi: CategoryService, private router: Router) {}

  ngOnInit() {
    forkJoin({ vehicules: this.vehiculesApi.liste(), categories: this.categoriesApi.liste() }).subscribe({
      next: ({ vehicules, categories }) => {
        this.vehicules = vehicules.slice(0, 3);
        this.categories = categories;
        this.chargement = false;
      },
      error: erreur => { this.erreur = messageErreur(erreur); this.chargement = false; }
    });
  }

  categorie(id: number) { return this.categories.find(categorie => categorie.id === id); }

  rechercher() {
    if (!periodeValide(this.dateDebut, this.dateFin)) {
      this.erreurPeriode = 'Choisissez une date de retour postérieure à la date de départ.';
      return;
    }
    this.erreurPeriode = '';
    this.router.navigate(['/vehicules'], { queryParams: { dateDebut: this.dateDebut, dateFin: this.dateFin } });
  }
}
