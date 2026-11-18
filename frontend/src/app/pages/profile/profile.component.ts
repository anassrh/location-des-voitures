import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { finalize } from 'rxjs';
import { messageErreur } from '../../models/affichage';
import { Utilisateur } from '../../models/models';
import { AuthService } from '../../services/auth.service';
import { UserService } from '../../services/user.service';

@Component({
  imports: [FormsModule],
  templateUrl: './profile.component.html',
  styleUrl: './profile.component.css'
})
export class ProfileComponent implements OnInit {
  profil: Utilisateur | null = null;
  noms = { nom: '', prenom: '' };
  chargement = true;
  enCours = false;
  erreur = '';
  succes = '';

  constructor(private auth: AuthService, private utilisateurs: UserService) {}

  ngOnInit() {
    this.auth.getCurrentUser().pipe(finalize(() => this.chargement = false)).subscribe({
      next: profil => {
        this.profil = profil;
        if (profil) this.noms = { nom: profil.nom, prenom: profil.prenom };
        else this.erreur = 'Votre session a expiré.';
      },
      error: erreur => this.erreur = messageErreur(erreur)
    });
  }

  enregistrer() {
    if (this.enCours) return;
    this.erreur = '';
    this.succes = '';
    this.enCours = true;
    this.utilisateurs.modifierProfil(this.noms).pipe(finalize(() => this.enCours = false)).subscribe({
      next: profil => {
        this.profil = profil;
        this.auth.utilisateur = profil;
        this.succes = 'Votre profil a été mis à jour.';
      },
      error: erreur => this.erreur = messageErreur(erreur)
    });
  }
}
