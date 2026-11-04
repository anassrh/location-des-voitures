# Application de gestion de location de véhicules

Application personnelle à vocation professionnelle destinée à gérer la location de véhicules, de la recherche d'un véhicule au suivi des réservations.

## Objectifs

- Centraliser la gestion des véhicules et de leurs catégories.
- Faciliter la recherche de véhicules disponibles et la réservation.
- Organiser l'accès aux fonctionnalités selon les rôles des utilisateurs.

## Fonctionnalités prévues

- Authentification et gestion des rôles `CLIENT`, `AGENT` et `ADMIN`.
- Gestion des catégories et des véhicules.
- Recherche de véhicules avec filtres et disponibilité.
- Création, suivi et annulation des réservations.

## Technologies prévues

| Domaine | Technologies |
| --- | --- |
| Backend | Java, Spring Boot, Spring Web, Spring Data JPA, Maven |
| Frontend | Angular, TypeScript, HTML, CSS |
| Base de données | PostgreSQL, hébergé sur Supabase pendant le développement |
| Tests | JUnit, Mockito, tests Angular, Selenium |
| DevOps | Docker, Docker Compose, Jenkins, GitLab, Docker Registry, déploiement Cloud |

## Architecture générale

```text
Angular → API REST Spring Boot → PostgreSQL
```

Le frontend Angular communiquera avec l'API REST Spring Boot. Le backend assurera la logique métier et l'accès à PostgreSQL avec Spring Data JPA.

## Statut du projet

Le projet est en préparation. Le développement des fonctionnalités est à venir.
