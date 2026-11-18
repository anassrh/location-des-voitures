import { Routes } from '@angular/router';
import { sessionGuard } from './guards/session.guard';
import { AccessComponent } from './pages/access/access.component';
import { AdminComponent } from './pages/admin/admin.component';
import { HomeComponent } from './pages/home/home.component';
import { LoginComponent } from './pages/login/login.component';
import { MyReservationsComponent } from './pages/my-reservations/my-reservations.component';
import { ProfileComponent } from './pages/profile/profile.component';
import { RegisterComponent } from './pages/register/register.component';
import { VehicleDetailComponent } from './pages/vehicle-detail/vehicle-detail.component';
import { VehiclesComponent } from './pages/vehicles/vehicles.component';

export const routes: Routes = [
  { path: '', component: HomeComponent, title: 'AutoLoc — Location de véhicules' },
  { path: 'vehicules', component: VehiclesComponent, title: 'Véhicules — AutoLoc' },
  { path: 'vehicules/:id', component: VehicleDetailComponent, title: 'Détail du véhicule — AutoLoc' },
  { path: 'connexion', component: LoginComponent, title: 'Connexion — AutoLoc' },
  { path: 'inscription', component: RegisterComponent, title: 'Inscription — AutoLoc' },
  { path: 'profil', component: ProfileComponent, canActivate: [sessionGuard], title: 'Mon profil — AutoLoc' },
  { path: 'mes-reservations', component: MyReservationsComponent, canActivate: [sessionGuard],
    data: { roles: ['CLIENT'] }, title: 'Mes réservations — AutoLoc' },
  { path: 'admin', component: AdminComponent, canActivate: [sessionGuard],
    data: { roles: ['ADMIN', 'AGENT'] }, title: 'Gestion — AutoLoc' },
  { path: 'acces-refuse', component: AccessComponent, title: 'Accès non autorisé — AutoLoc' },
  { path: '**', redirectTo: '' }
];
