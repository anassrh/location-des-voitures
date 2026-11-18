import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Noms, Role, Utilisateur } from '../models/models';

@Injectable({ providedIn: 'root' })
export class UserService {
  constructor(private http: HttpClient) {}
  modifierProfil(noms: Noms) { return this.http.put<Utilisateur>('/api/utilisateurs/me', noms); }
  liste() { return this.http.get<Utilisateur[]>('/api/utilisateurs'); }
  detail(id: number) { return this.http.get<Utilisateur>('/api/utilisateurs/' + id); }
  modifierRole(id: number, role: Role) { return this.http.put<Utilisateur>('/api/utilisateurs/' + id + '/role', { role }); }
}
