import { Component } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { messageErreur } from '../../models/affichage';
import { AuthService } from '../../services/auth.service';

@Component({
  imports: [FormsModule, RouterLink],
  templateUrl: './register.component.html',
  styleUrl: './register.component.css'
})
export class RegisterComponent {
  inscription = { nom: '', prenom: '', email: '', motDePasse: '' };
  enCours = false;
  erreur = '';

  constructor(private auth: AuthService, private router: Router) {}

  inscrire() {
    if (this.enCours) return;
    this.enCours = true;
    this.erreur = '';
    this.auth.register(this.inscription).pipe(finalize(() => this.enCours = false)).subscribe({
      next: () => this.router.navigate(['/connexion'], { queryParams: { inscrit: 1 } }),
      error: erreur => this.erreur = messageErreur(erreur)
    });
  }
}
