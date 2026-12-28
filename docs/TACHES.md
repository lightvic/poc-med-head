# Suivi des tâches

## Tâches ajoutées

- [ ] **T1 (C3)** — Rédiger l'hypothèse de la PoC et ses mesures.
  - **Terminé quand :** chaque critère (200 ms à 800 req/s, 90 % de bon acheminement, part système des 12 min) a une méthode de mesure.
  - **Dépendances :** aucune indiquée dans les éléments disponibles.
  - **2026-12-28 —** Méthodes documentées pour les trois critères ; borne des 12 minutes précisée (réception API → réservation confirmée, rapportée à 720 s). Vérifications : Maven indisponible (`mvn: command not found`), aucune source de tests ou configuration de lint Markdown dans le dépôt ; `git diff --check` signale seulement un espace vide final préexistant dans `README.md`. Limites : aucun flux métier ni test de mesure disponible dans cette version ; percentile p95 proposé pour le seuil de 200 ms, à valider.
