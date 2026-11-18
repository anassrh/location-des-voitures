import { Component, OnInit } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { catchError, finalize, forkJoin, of } from 'rxjs';
import { Reservation, Vehicule, libellesReservation } from '../../models/models';
import { messageErreur, nombreJours } from '../../models/affichage';
import { ReservationService } from '../../services/reservation.service';
import { VehicleService } from '../../services/vehicle.service';

@Component({
  imports: [CurrencyPipe, RouterLink],
  templateUrl: './my-reservations.component.html',
  styleUrl: './my-reservations.component.css'
})
export class MyReservationsComponent implements OnInit {
  reservations: Reservation[] = [];
  vehicules: Vehicule[] = [];
  chargement = true;
  annulation: number | null = null;
  erreur = '';
  succes = '';
  readonly libelles = libellesReservation;
  readonly nombreJours = nombreJours;

  constructor(private reservationsApi: ReservationService, private vehiculesApi: VehicleService) {}

  ngOnInit() {
    forkJoin({
      reservations: this.reservationsApi.personnelles(),
      vehicules: this.vehiculesApi.liste().pipe(catchError(() => of([])))
    }).pipe(finalize(() => this.chargement = false)).subscribe({
      next: donnees => { this.reservations = donnees.reservations; this.vehicules = donnees.vehicules; },
      error: erreur => this.erreur = messageErreur(erreur)
    });
  }

  libelleVehicule(id: number) {
    const vehicule = this.vehicules.find(vehicule => vehicule.id === id);
    return vehicule ? vehicule.marque + ' ' + vehicule.modele : 'Véhicule n°' + id;
  }

  annuler(id: number) {
    if (this.annulation !== null || !window.confirm('Annuler cette réservation ?')) return;
    this.annulation = id;
    this.erreur = '';
    this.succes = '';
    this.reservationsApi.annuler(id).pipe(finalize(() => this.annulation = null)).subscribe({
      next: reservation => {
        this.reservations = this.reservations.map(element => element.id === id ? reservation : element);
        this.succes = 'La réservation a été annulée.';
        this.reservationsApi.personnelles().subscribe({
          next: liste => this.reservations = liste,
          error: erreur => this.erreur = messageErreur(erreur)
        });
      },
      error: erreur => this.erreur = messageErreur(erreur)
    });
  }
}
