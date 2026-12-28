# Suivi des tâches

## Tâches ajoutées

- [ ] **T1 (C3)** — Rédiger l'hypothèse de la PoC et ses mesures.
  - **Terminé quand :** chaque critère (200 ms à 800 req/s, 90 % de bon acheminement, part système des 12 min) a une méthode de mesure.
  - **Dépendances :** aucune indiquée dans les éléments disponibles.
  - **2026-12-28 —** Méthodes documentées pour les trois critères ; borne des 12 minutes précisée (réception API → réservation confirmée, rapportée à 720 s). Vérifications : Maven indisponible (`mvn: command not found`), aucune source de tests ou configuration de lint Markdown dans le dépôt ; `git diff --check` signale seulement un espace vide final préexistant dans `README.md`. Limites : aucun flux métier ni test de mesure disponible dans cette version ; percentile p95 proposé pour le seuil de 200 ms, à valider.
- [ ] **T2 (C4)** — Écrire les scénarios BDD : cas nominal, aucun lit, spécialité inconnue, et deux demandes pour le dernier lit.
  - **Terminé quand :** les quatre scénarios sont lisibles par un non-technicien.
  - **Dépendances :** aucune indiquée dans les éléments disponibles.
  - **2026-12-28 —** Quatre scénarios Gherkin en français rédigés : orientation nominale, aucun lit, spécialité absente du référentiel NHS, et deux demandes simultanées pour un seul lit. Vérifications : `git diff --check` ; tests non exécutés, `mvn test` échoue car Maven n'est pas installé et le projet ne déclare pas Cucumber. Limites : les scénarios ne disposent pas encore d'étapes d'exécution ; `contract/openapi.yaml` est absent.
  - **Complément demandé (2026-12-28) —** Maven 3.10.3 et OpenJDK 27 installés avec Homebrew. `mvn -Dmaven.repo.local=/private/tmp/medhead-maven-repository test` affiche `BUILD SUCCESS`, mais n'exécute aucun test : aucun rapport Surefire ni test Java n'existe, et Cucumber n'est pas configuré. La tâche reste décochée faute de tests exécutables.
  - **Complément en cours (2026-12-28) —** Ajouter Cucumber pour découvrir et exécuter le fichier de scénarios.
  - **2026-12-28 —** Framework Maven Cucumber-JVM 8.1.0 ajouté (`cucumber-java`, moteur JUnit Platform et suite JUnit Platform). Vérification : `mvn -Dmaven.repo.local=/private/tmp/medhead-maven-repository test` affiche `BUILD SUCCESS`. Limite : aucune suite ni définition d'étapes créée, donc aucun scénario exécuté, conformément au périmètre demandé.
