import { Component, Input } from '@angular/core';
import { CurrencyPipe, DecimalPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { Categorie, Periode, Vehicule, libellesVehicule } from '../../models/models';
import { remplacerPhoto } from '../../models/affichage';

@Component({
  selector: 'app-vehicle-card',
  imports: [CurrencyPipe, DecimalPipe, RouterLink],
  templateUrl: './vehicle-card.component.html',
  styleUrl: './vehicle-card.component.css'
})
export class VehicleCardComponent {
  @Input({ required: true }) vehicule!: Vehicule;
  @Input() categorie?: Categorie;
  @Input() periode: Periode | null = null;
  readonly libelles = libellesVehicule;
  readonly remplacerPhoto = remplacerPhoto;
}
