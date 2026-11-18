export type Role = 'CLIENT' | 'AGENT' | 'ADMIN';
export type StatutVehicule = 'DISPONIBLE' | 'LOUE' | 'EN_MAINTENANCE' | 'HORS_SERVICE';
export type StatutReservation = 'EN_ATTENTE' | 'CONFIRMEE' | 'EN_COURS' | 'TERMINEE' | 'ANNULEE';

export interface Identifiants { email: string; motDePasse: string; }
export interface Noms { nom: string; prenom: string; }
export interface Inscription extends Identifiants, Noms {}
export interface Utilisateur extends Noms { id: number; email: string; role: Role; }
export interface Categorie { id: number; nom: string; tarifJournalier: number; }
export interface DonneesVehicule {
  marque: string; modele: string; immatriculation: string; annee: number;
  kilometrage: number; photo: string | null; statut: StatutVehicule; categorieId: number;
}
export interface Vehicule extends DonneesVehicule { id: number; }
export interface Periode { dateDebut: string; dateFin: string; }
export interface CreationReservation extends Periode { vehiculeId: number; }
export interface Reservation extends CreationReservation {
  id: number; clientId: number; prixJournalierApplique: number; prixTotal: number; statut: StatutReservation;
}

export const libellesReservation: Record<StatutReservation, string> = {
  EN_ATTENTE: 'En attente', CONFIRMEE: 'Confirmée', EN_COURS: 'En cours',
  TERMINEE: 'Terminée', ANNULEE: 'Annulée'
};
export const libellesVehicule: Record<StatutVehicule, string> = {
  DISPONIBLE: 'Disponible', LOUE: 'Loué', EN_MAINTENANCE: 'En maintenance', HORS_SERVICE: 'Hors service'
};
