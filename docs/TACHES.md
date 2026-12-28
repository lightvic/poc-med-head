# Suivi des tâches

## Tâches ajoutées

- [ ] **T1 (C3)** — Rédiger l'hypothèse de la PoC et ses mesures.
  - **Terminé quand :** chaque critère (200 ms à 800 req/s, 90 % de bon acheminement, part système des 12 min) a une méthode de mesure.
  - **Dépendances :** aucune indiquée dans les éléments disponibles.
  - **2026-12-28 —** Méthodes documentées pour les trois critères ; borne des 12 minutes précisée (réception API → réservation confirmée, rapportée à 720 s). Vérifications : Maven indisponible (`mvn: command not found`), aucune source de tests ou configuration de lint Markdown dans le dépôt ; `git diff --check` signale seulement un espace vide final préexistant dans `../README.md`. Limites : aucun flux métier ni test de mesure disponible dans cette version ; percentile p95 proposé pour le seuil de 200 ms, à valider.
- [ ] **T2 (C4)** — Écrire les scénarios BDD : cas nominal, aucun lit, spécialité inconnue, et deux demandes pour le dernier lit.
  - **Terminé quand :** les quatre scénarios sont lisibles par un non-technicien.
  - **Dépendances :** aucune indiquée dans les éléments disponibles.
  - **2026-12-28 —** Quatre scénarios Gherkin en français rédigés : orientation nominale, aucun lit, spécialité absente du référentiel NHS, et deux demandes simultanées pour un seul lit. Vérifications : `git diff --check` ; tests non exécutés, `mvn test` échoue car Maven n'est pas installé et le projet ne déclare pas Cucumber. Limites : les scénarios ne disposent pas encore d'étapes d'exécution ; `../contract/openapi.yaml` est absent.
  - **Complément demandé (2026-12-28) —** Maven 3.10.3 et OpenJDK 27 installés avec Homebrew. `mvn -Dmaven.repo.local=/private/tmp/medhead-maven-repository test` affiche `BUILD SUCCESS`, mais n'exécute aucun test : aucun rapport Surefire ni test Java n'existe, et Cucumber n'est pas configuré. La tâche reste décochée faute de tests exécutables.
  - **Complément en cours (2026-12-28) —** Ajouter Cucumber pour découvrir et exécuter le fichier de scénarios.
  - **2026-12-28 —** Framework Maven Cucumber-JVM 8.1.0 ajouté (`cucumber-java`, moteur JUnit Platform et suite JUnit Platform). Vérification : `mvn -Dmaven.repo.local=/private/tmp/medhead-maven-repository test` affiche `BUILD SUCCESS`. Limite : aucune suite ni définition d'étapes créée, donc aucun scénario exécuté, conformément au périmètre demandé.
- [x] T1 — C5 : Définir `../contract/openapi.yaml` : spécialités, demande d'urgence, erreurs, idempotence.
  - Terminé quand : le contrat est validé et un mock est disponible.
  - Dépendances : C1.
  - En cours (2026-12-28)
  - Bloquée (2026-12-28) : `docs/TACHES.md` était absent et C1 n'est pas enregistrée; sa réalisation ne peut pas être vérifiée. Le contrat et l'application front nécessaires au mock sont également absents. Aucun code ni test n'a été exécuté.
  - Correction (2026-12-28) : C1 est déjà réalisée (structure du dépôt et README en place; documents d'architecture fournis séparément). La dépendance est satisfaite.
  - En cours (2026-12-28) : reprise de C5 après confirmation de C1.
  - Terminé (2026-12-28) : YAML analysé et références OpenAPI locales résolues; 9 tests passent; compilation Python OK. Mock accessible sur localhost:8088. Limites : données en mémoire et fictives, authentification JWT simulée par un jeton local; aucun linter ni validateur OpenAPI tiers n'est configuré dans le dépôt.
  - Complément (2026-12-28) : conformité OpenAPI vérifiée avec `openapi-spec-validator 0.7.2` temporaire; lint Ruff (cible Python 3.9), compilation et 9 tests réussis. Aucun outil de validation n'a été ajouté au dépôt.
- [x] **T2 (B1)** — Initialiser Spring Boot en architecture hexagonale.
  - **Terminé quand :** le build passe et le domaine ne dépend d'aucun framework.
  - **Dépendances :** C1 (satisfaite : structure du dépôt et contrat réalisés).
  - **En cours (2026-12-28)**
  - **Terminé (2026-12-28) —** `mvn -B -ntp -Dmaven.repo.local=/private/tmp/medhead-maven-repository test` : `BUILD SUCCESS`; recherche des imports Spring/Jakarta/Javax/Lombok/Hibernate dans `domain` : aucun résultat. Limites : aucun test Java n'est découvert; `mvn package` et le démarrage Spring Boot bloquent car Maven Central est inaccessible et les plugins/artéfacts requis ne sont pas en cache. Swagger UI reste à mettre en place quand les dépendances seront disponibles.
