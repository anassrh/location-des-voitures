# Validation du webhook GitLab

Le pipeline Jenkins `autoloc-ci-cd` peut être déclenché automatiquement par un événement Push GitLab sur la branche `main`.

Cette modification de documentation permet de tester la chaîne suivante sans modifier les fonctionnalités de l'application :

Git Push → GitLab Webhook → ngrok → Jenkins → Tests → Docker Push → Docker Deploy.

Après publication du commit, vérifier la livraison du webhook dans GitLab, le déclenchement automatique du build Jenkins et la réussite du pipeline. Vérifier ensuite que l'application reste accessible et que les données PostgreSQL Deploy sont conservées.

## Résultat confirmé

Un véritable Git Push sur la branche `main` a produit un Push Event GitLab transmis via ngrok au webhook Jenkins. Le pipeline `autoloc-ci-cd` s'est déclenché automatiquement.

Le build **#13** s'est terminé avec **SUCCESS**. Les étapes Docker Push et Docker Deploy ont réussi. Les métadonnées et les logs Jenkins consultés lors de l'audit final confirment le déclenchement GitLab et le résultat du build.

Cette validation porte sur la chaîne Push → Webhook → ngrok → Jenkins → Docker Push → Docker Deploy. Elle ne remplace pas la vérification de sécurité du refus des autres routes publiques. Voir le [guide DevOps](devops.md) et le [scénario de démonstration](demonstration.md).
