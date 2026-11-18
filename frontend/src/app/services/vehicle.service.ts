import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { DonneesVehicule, Vehicule } from '../models/models';

@Injectable({ providedIn: 'root' })
export class VehicleService {
  constructor(private http: HttpClient) {}
  liste() { return this.http.get<Vehicule[]>('/api/vehicules'); }
  detail(id: number) { return this.http.get<Vehicule>('/api/vehicules/' + id); }
  disponibles(dateDebut: string, dateFin: string) {
    return this.http.get<Vehicule[]>('/api/vehicules/disponibles', { params: { dateDebut, dateFin } });
  }
  ajouter(vehicule: DonneesVehicule) { return this.http.post<Vehicule>('/api/vehicules', vehicule); }
  modifier(id: number, vehicule: DonneesVehicule) { return this.http.put<Vehicule>('/api/vehicules/' + id, vehicule); }
  supprimer(id: number) { return this.http.delete<void>('/api/vehicules/' + id); }
}
