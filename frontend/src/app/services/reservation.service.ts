import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { CreationReservation, Reservation, StatutReservation } from '../models/models';

@Injectable({ providedIn: 'root' })
export class ReservationService {
  constructor(private http: HttpClient) {}
  creer(demande: CreationReservation) { return this.http.post<Reservation>('/api/reservations', demande); }
  personnelles() { return this.http.get<Reservation[]>('/api/reservations/me'); }
  liste() { return this.http.get<Reservation[]>('/api/reservations'); }
  annuler(id: number) { return this.http.put<Reservation>('/api/reservations/' + id + '/annuler', null); }
  modifierStatut(id: number, statut: StatutReservation) {
    return this.http.put<Reservation>('/api/reservations/' + id + '/statut', { statut });
  }
}
