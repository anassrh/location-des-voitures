import { Component, OnInit } from '@angular/core';
import { CurrencyPipe, DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { Observable, finalize, forkJoin } from 'rxjs';
import {
  Categorie, DonneesVehicule, Reservation, Role, StatutReservation, StatutVehicule, Utilisateur, Vehicule,
  libellesReservation, libellesVehicule
} from '../../models/models';
import { messageErreur } from '../../models/affichage';
import { AuthService } from '../../services/auth.service';
import { CategoryService } from '../../services/category.service';
import { VehicleService } from '../../services/vehicle.service';
import { UserService } from '../../services/user.service';
import { ReservationService } from '../../services/reservation.service';

type Section = 'reservations' | 'vehicules' | 'categories' | 'utilisateurs';

@Component({
  imports: [FormsModule, CurrencyPipe, DecimalPipe],
  templateUrl: './admin.component.html',
  styleUrl: './admin.component.css'
})
export class AdminComponent implements OnInit {
  section: Section = 'reservations';
  categories: Categorie[] = [];
  vehicules: Vehicule[] = [];
  utilisateurs: Utilisateur[] = [];
  reservations: Reservation[] = [];
  categorie = { nom: '', tarifJournalier: 0 };
  categorieId: number | null = null;
  vehicule = this.nouveauVehicule();
  vehiculeId: number | null = null;
  selection: Utilisateur | null = null;
  roleChoisi: Role = 'CLIENT';
  chargement = false;
  enCours = false;
  erreur = '';
  succes = '';
  readonly roles: Role[] = ['CLIENT', 'AGENT', 'ADMIN'];
  readonly statuts: StatutVehicule[] = ['DISPONIBLE', 'LOUE', 'EN_MAINTENANCE', 'HORS_SERVICE'];
  readonly libellesVehicule = libellesVehicule;
  readonly libellesReservation = libellesReservation;

  constructor(public auth: AuthService, private categoriesApi: CategoryService, private vehiculesApi: VehicleService,
              private utilisateursApi: UserService, private reservationsApi: ReservationService, private router: Router) {}

  ngOnInit() { this.charger(); }

  ouvrir(section: Section) {
    this.section = section;
    this.succes = '';
    this.selection = null;
    this.charger();
  }

  charger() {
    this.chargement = true;
    this.erreur = '';
    const fin = () => this.chargement = false;
    const echec = (erreur: unknown) => this.erreur = messageErreur(erreur);

    switch (this.section) {
      case 'categories':
        this.categoriesApi.liste().pipe(finalize(fin)).subscribe({
          next: categories => this.categories = categories, error: echec
        });
        break;
      case 'vehicules':
        forkJoin({ categories: this.categoriesApi.liste(), vehicules: this.vehiculesApi.liste() })
          .pipe(finalize(fin)).subscribe({
            next: donnees => { this.categories = donnees.categories; this.vehicules = donnees.vehicules; },
            error: echec
          });
        break;
      case 'utilisateurs':
        this.utilisateursApi.liste().pipe(finalize(fin)).subscribe({
          next: utilisateurs => this.utilisateurs = utilisateurs, error: echec
        });
        break;
      case 'reservations':
        this.reservationsApi.liste().pipe(finalize(fin)).subscribe({
          next: reservations => this.reservations = reservations, error: echec
        });
        break;
    }
  }

  choisirCategorie(categorie?: Categorie) {
    this.categorieId = categorie?.id ?? null;
    this.categorie = categorie ? { nom: categorie.nom, tarifJournalier: categorie.tarifJournalier }
      : { nom: '', tarifJournalier: 0 };
  }

  enregistrerCategorie() {
    const donnees = { ...this.categorie };
    const requete = this.categorieId === null ? this.categoriesApi.ajouter(donnees)
      : this.categoriesApi.modifier(this.categorieId, donnees);
    this.enregistrer(requete, 'Catégorie enregistrée.', () => this.choisirCategorie());
  }

  supprimerCategorie(id: number) {
    if (window.confirm('Supprimer cette catégorie ?')) {
      this.enregistrer(this.categoriesApi.supprimer(id), 'Catégorie supprimée.', () => this.choisirCategorie());
    }
  }

  choisirVehicule(vehicule?: Vehicule) {
    this.vehiculeId = vehicule?.id ?? null;
    this.vehicule = vehicule ? {
      marque: vehicule.marque, modele: vehicule.modele, immatriculation: vehicule.immatriculation,
      annee: vehicule.annee, kilometrage: vehicule.kilometrage, photo: vehicule.photo,
      statut: vehicule.statut, categorieId: vehicule.categorieId
    } : this.nouveauVehicule();
  }

  enregistrerVehicule() {
    const donnees = { ...this.vehicule, photo: this.vehicule.photo?.trim() || null };
    const requete = this.vehiculeId === null ? this.vehiculesApi.ajouter(donnees)
      : this.vehiculesApi.modifier(this.vehiculeId, donnees);
    this.enregistrer(requete, 'Véhicule enregistré.', () => this.choisirVehicule());
  }

  supprimerVehicule(id: number) {
    if (window.confirm('Supprimer ce véhicule ?')) {
      this.enregistrer(this.vehiculesApi.supprimer(id), 'Véhicule supprimé.', () => this.choisirVehicule());
    }
  }

  consulterUtilisateur(id: number) {
    this.enCours = true;
    this.erreur = '';
    this.succes = '';
    this.selection = null;
    this.utilisateursApi.detail(id).pipe(finalize(() => this.enCours = false)).subscribe({
      next: utilisateur => { this.selection = utilisateur; this.roleChoisi = utilisateur.role; },
      error: erreur => this.erreur = messageErreur(erreur)
    });
  }

  enregistrerRole() {
    const utilisateur = this.selection;
    if (!utilisateur || this.roleChoisi === utilisateur.role) return;
    const changementPersonnel = utilisateur.id === this.auth.utilisateur?.id;
    this.enregistrer(this.utilisateursApi.modifierRole(utilisateur.id, this.roleChoisi), 'Rôle mis à jour.', () => {
      this.selection = null;
      if (changementPersonnel) {
        this.auth.getCurrentUser().subscribe({
          next: profil => {
            this.utilisateurs = [];
            if (profil?.role === 'AGENT') this.ouvrir('reservations');
            else this.router.navigate(['/profil']);
          },
          error: erreur => this.erreur = messageErreur(erreur)
        });
      }
    }, !changementPersonnel);
  }

  statutSuivant(statut: StatutReservation): StatutReservation | null {
    switch (statut) {
      case 'EN_ATTENTE': return 'CONFIRMEE';
      case 'CONFIRMEE': return 'EN_COURS';
      case 'EN_COURS': return 'TERMINEE';
      default: return null;
    }
  }

  modifierStatut(id: number, statut: StatutReservation) {
    this.enregistrer(this.reservationsApi.modifierStatut(id, statut), 'Statut de la réservation mis à jour.');
  }

  nomCategorie(id: number) { return this.categories.find(categorie => categorie.id === id)?.nom || 'Catégorie n°' + id; }

  private nouveauVehicule(): DonneesVehicule {
    return { marque: '', modele: '', immatriculation: '', annee: new Date().getFullYear(),
      kilometrage: 0, photo: null, statut: 'DISPONIBLE', categorieId: 0 };
  }

  private enregistrer(requete: Observable<unknown>, message: string, apres?: () => void, recharger = true) {
    if (this.enCours) return;
    this.enCours = true;
    this.erreur = '';
    this.succes = '';
    requete.pipe(finalize(() => this.enCours = false)).subscribe({
      next: () => { this.succes = message; apres?.(); if (recharger) this.charger(); },
      error: erreur => this.erreur = messageErreur(erreur)
    });
  }
}
