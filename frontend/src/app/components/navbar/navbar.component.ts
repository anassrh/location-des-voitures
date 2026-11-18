import { Component } from '@angular/core';
import { Router, RouterLink, RouterLinkActive } from '@angular/router';
import { finalize } from 'rxjs';
import { messageErreur } from '../../models/affichage';
import { AuthService } from '../../services/auth.service';

@Component({
  selector: 'app-navbar',
  imports: [RouterLink, RouterLinkActive],
  templateUrl: './navbar.component.html',
  styleUrl: './navbar.component.css'
})
export class NavbarComponent {
  menuOuvert = false;
  deconnexionEnCours = false;
  erreurDeconnexion = '';

  constructor(public auth: AuthService, private router: Router) {}

  deconnecter() {
    if (this.deconnexionEnCours) return;
    this.erreurDeconnexion = '';
    this.deconnexionEnCours = true;
    this.auth.logout().pipe(finalize(() => this.deconnexionEnCours = false)).subscribe({
      next: () => {
        this.menuOuvert = false;
        this.router.navigate(['/connexion'], { replaceUrl: true });
      },
      error: erreur => this.erreurDeconnexion = messageErreur(erreur)
    });
  }
}
