import { HttpErrorResponse } from '@angular/common/http';
import { describe, expect, it } from 'vitest';
import { dateAujourdhui, messageErreur, nombreJours, periodeValide } from './affichage';

describe('Affichage des réservations', () => {
  it('compte trois jours entre le départ du 10 et le retour du 13', () => {
    expect(nombreJours('2027-03-10', '2027-03-13')).toBe(3);
  });

  it('refuse une période dont le retour coïncide avec le départ', () => {
    const aujourdHui = dateAujourdhui();
    expect(periodeValide(aujourdHui, aujourdHui)).toBe(false);
  });

  it('présente au client le détail du conflit renvoyé par le serveur', () => {
    const detail = 'Le véhicule est indisponible sur cette période.';
    expect(messageErreur(new HttpErrorResponse({ status: 409, error: { detail } }))).toBe(detail);
  });
});
