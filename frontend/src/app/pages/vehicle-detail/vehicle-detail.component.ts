import { Component, OnInit } from '@angular/core';
import { CurrencyPipe, DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize, forkJoin } from 'rxjs';
import { Categorie, Reservation, Vehicule, libellesVehicule } from '../../models/models';
import { dateAujourdhui, messageErreur, nombreJours, periodeValide, remplacerPhoto } from '../../models/affichage';
import { AuthService } from '../../services/auth.service';
import { CategoryService } from '../../services/category.service';
import { ReservationService } from '../../services/reservation.service';
import { VehicleService } from '../../services/vehicle.service';

@Component({
  imports: [FormsModule, CurrencyPipe, DecimalPipe, RouterLink],
  templateUrl: './vehicle-detail.component.html',
  styleUrl: './vehicle-detail.component.css'
})
export class VehicleDetailComponent implements OnInit {
  vehicule: Vehicule | null = null;
  categorie?: Categorie;
  reservation: Reservation | null = null;
  dateDebut = '';
  dateFin = '';
  chargement = true;
  enCours = false;
  erreur = '';
  readonly aujourdHui = dateAujourdhui();
  readonly libelles = libellesVehicule;
  readonly remplacerPhoto = remplacerPhoto;

  constructor(private route: ActivatedRoute, private router: Router, public auth: AuthService,
              private vehicules: VehicleService, private categories: CategoryService, private reservations: ReservationService) {}

  ngOnInit() {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    this.dateDebut = this.route.snapshot.queryParamMap.get('dateDebut') || '';
    this.dateFin = this.route.snapshot.queryParamMap.get('dateFin') || '';
    forkJoin({ vehicule: this.vehicules.detail(id), categories: this.categories.liste() })
      .pipe(finalize(() => this.chargement = false)).subscribe({
        next: ({ vehicule, categories }) => {
          this.vehicule = vehicule;
          this.categorie = categories.find(categorie => categorie.id === vehicule.categorieId);
        },
        error: erreur => this.erreur = messageErreur(erreur)
      });
  }

  get jours() { return Math.max(0, nombreJours(this.dateDebut, this.dateFin)); }

  reserver() {
    if (!this.vehicule || this.enCours || this.reservation) return;
    if (!periodeValide(this.dateDebut, this.dateFin)) {
      this.erreur = 'Choisissez une période valide avec un retour après le départ.';
      return;
    }
    if (!this.auth.isLoggedIn()) {
      const retour = this.router.createUrlTree(['/vehicules', this.vehicule.id], {
        queryParams: { dateDebut: this.dateDebut, dateFin: this.dateFin }
      });
      this.router.navigate(['/connexion'], { queryParams: { retour: this.router.serializeUrl(retour) } });
      return;
    }
    this.erreur = '';
    this.enCours = true;
    this.reservations.creer({ vehiculeId: this.vehicule.id, dateDebut: this.dateDebut, dateFin: this.dateFin })
      .pipe(finalize(() => this.enCours = false)).subscribe({
        next: reservation => this.reservation = reservation,
        error: erreur => this.erreur = messageErreur(erreur)
      });
  }
}
