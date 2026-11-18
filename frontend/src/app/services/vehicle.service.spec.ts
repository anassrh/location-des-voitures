import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { Vehicule } from '../models/models';
import { VehicleService } from './vehicle.service';

describe('VehicleService', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
  });

  afterEach(() => TestBed.inject(HttpTestingController).verify());

  it('demande les disponibilités pour les deux dates et transmet la réponse', () => {
    const vehicule: Vehicule = {
      id: 2, marque: 'Renault', modele: 'Clio', immatriculation: 'DEMO-001',
      annee: 2023, kilometrage: 18400, photo: null, statut: 'DISPONIBLE', categorieId: 1
    };
    let resultats: Vehicule[] = [];
    TestBed.inject(VehicleService).disponibles('2027-03-10', '2027-03-13')
      .subscribe(valeur => resultats = valeur);

    const requete = TestBed.inject(HttpTestingController).expectOne(
      '/api/vehicules/disponibles?dateDebut=2027-03-10&dateFin=2027-03-13'
    );
    expect(requete.request.method).toBe('GET');
    requete.flush([vehicule]);
    expect(resultats).toEqual([vehicule]);
  });
});
