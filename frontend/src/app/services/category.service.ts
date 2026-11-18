import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Categorie } from '../models/models';

@Injectable({ providedIn: 'root' })
export class CategoryService {
  constructor(private http: HttpClient) {}
  liste() { return this.http.get<Categorie[]>('/api/categories'); }
  ajouter(categorie: Omit<Categorie, 'id'>) { return this.http.post<Categorie>('/api/categories', categorie); }
  modifier(id: number, categorie: Omit<Categorie, 'id'>) {
    return this.http.put<Categorie>('/api/categories/' + id, categorie);
  }
  supprimer(id: number) { return this.http.delete<void>('/api/categories/' + id); }
}
