import { Component } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { messageErreur } from '../../models/affichage';
import { AuthService } from '../../services/auth.service';

@Component({
  imports: [FormsModule, RouterLink],
  templateUrl: './login.component.html',
  styleUrl: './login.component.css'
})
export class LoginComponent {
  identifiants = { email: '', motDePasse: '' };
  enCours = false;
  erreur = '';
  readonly compteCree: boolean;
  readonly indisponible: boolean;

  constructor(public auth: AuthService, private router: Router, private route: ActivatedRoute) {
    this.compteCree = route.snapshot.queryParamMap.has('inscrit');
    this.indisponible = route.snapshot.queryParamMap.has('indisponible');
  }

  connecter() {
    if (this.enCours || this.auth.sessionEnCours) return;
    this.enCours = true;
    this.erreur = '';
    this.auth.login(this.identifiants).pipe(finalize(() => this.enCours = false)).subscribe({
      next: utilisateur => {
        this.identifiants.motDePasse = '';
        if (!utilisateur) {
          this.erreur = 'La session n’a pas pu être ouverte.';
          return;
        }
        const retour = this.route.snapshot.queryParamMap.get('retour');
        if (retour?.startsWith('/') && !retour.startsWith('//')) {
          this.router.navigateByUrl(retour);
        } else {
          this.router.navigate([utilisateur.role === 'CLIENT' ? '/mes-reservations' : '/admin']);
        }
      },
      error: erreur => this.erreur = messageErreur(erreur)
    });
  }
}
