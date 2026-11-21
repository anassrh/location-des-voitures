# Validation du webhook GitLab

Le pipeline Jenkins `autoloc-ci-cd` peut être déclenché automatiquement par un événement Push GitLab sur la branche `main`.

Cette modification de documentation permet de tester la chaîne suivante sans modifier les fonctionnalités de l'application :

Git Push → GitLab Webhook → ngrok → Jenkins → Tests → Docker Push → Docker Deploy.

Après publication du commit, vérifier la livraison du webhook dans GitLab, le déclenchement automatique du build Jenkins et la réussite du pipeline. Vérifier ensuite que l'application reste accessible et que les données PostgreSQL Deploy sont conservées.

La validation complète reste à confirmer après ce test réel.
