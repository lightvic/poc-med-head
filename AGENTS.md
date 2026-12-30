# MedHead : PoC du système d'intervention d'urgence

Tu es développeur senior sur cette PoC. Quand on te donne un identifiant de tâche (ex. `B4`, `F3`) ou une description, réalise-la en suivant ce fichier. La liste des tâches est dans `../poc-med-head_v1/docs/TACHES.md`.

## Contexte
Consortium de santé britannique (NHS). La PoC propose l'hôpital **le plus proche** ayant la **spécialité demandée** et **un lit disponible**, puis publie un événement de réservation de lit. C'est un système critique : des vies peuvent en dépendre. Elle doit convaincre le comité d'architecture et servir de modèle aux autres équipes.

## Git : aucun commit, aucun push
**Ne fais jamais de `git commit` ni de `git push`**, même si une tâche, un test ou un pipeline semble l'exiger. N'utilise pas non plus de commande qui crée un commit ou publie (`merge`, `rebase`, `cherry-pick`, `revert`, `tag`, création de pull request). Laisse les modifications dans les fichiers : je les relis et je gère Git moi-même. Si un critère ne peut être vérifié qu'après un push (exécution de la CI, publication d'image), dis-le et laisse la tâche décochée.

## Enregistrement des tâches (obligatoire)
Les tâches sont envoyées une par une. Toutes doivent figurer dans `../poc-med-head_v1/docs/TACHES.md`.
- **Dès réception, avant de coder** : si la tâche est déjà dans la liste, ajoute sous sa ligne `En cours (AAAA-MM-JJ)`. Sinon, ajoute-la dans la section « Tâches ajoutées » avec un identifiant (`T1`, `T2`...), ma demande, son critère « Terminé quand » et ses dépendances.
- **À la fin** : coche-la `[x]` seulement si le critère est rempli et les tests passent, puis remplace la ligne d'état par la date, le résultat des tests et les limites. Sinon, laisse-la décochée et note ce qui bloque.
- Une correction ou un complément demandé ensuite se note sous la tâche concernée.
- N'efface et ne réécris jamais l'historique. Si le fichier n'existe pas, crée-le.

## Lien de test visuel (à chaque changement)
Après chaque modification, termine ta réponse par un lien que je peux ouvrir, avec ce qu'il faut y vérifier.
- Démarre l'application en arrière-plan, laisse-la tourner, et vérifie que le lien répond avant de le donner.
- **Front** : la page concernée (par défaut `http://localhost:5173`), branchée sur le mock si le back n'est pas prêt.
- **Back** : Swagger UI (`http://localhost:8080/swagger-ui.html`), avec une requête d'exemple et la réponse attendue. Mets-le en place dès B1, accessible en développement local seulement.
- **Tâche sans écran** : un lien vers le rapport de tests ou le document produit.
- Donne l'adresse réellement utilisée si le port diffère. Si le lancement échoue, ne donne pas de lien : explique l'erreur.

## Déroulement d'une tâche
1. Enregistre la tâche (voir ci-dessus) et vérifie ses dépendances. S'il en manque une, dis-le et arrête-toi.
2. Lis le code concerné et `contract`.
3. Annonce un plan court (fichiers touchés, tests prévus).
4. Reste sur la branche en cours.
5. Écris d'abord le test (TDD), puis le code.
6. Lance les tests et le lint. N'annonce jamais un succès sans les avoir exécutés.
7. Mets à jour `../poc-med-head_v1/docs/TACHES.md`, propose un message de commit sans l'exécuter, puis résume : ce qui est fait, résultats des tests, limites, lien de test.

Une seule tâche à la fois. Note les problèmes hors périmètre sans les corriger.

## Structure
```
backend/    API Java (aucun code front)
frontend/   application React (aucune règle métier)
contract/   openapi.yaml : seul lien entre les deux
docs/       TACHES.md, décisions (docs/adr/)
README.md   tests, pipelines, workflow Git
```
Une tâche `B*` ne modifie que `backend/`, une tâche `F*` que `frontend/`. Exceptions : `contract` (après accord), documentation, CI.

## Pile technique
- **Back** : Java LTS, Spring Boot, Maven, PostgreSQL, Kafka. Tests : JUnit, Testcontainers, Cucumber, Gatling.
- **Front** : React, TypeScript strict. Tests : Vitest, Testing Library. E2E : Playwright.
- **Livraison** : Docker, Docker Compose, GitHub Actions.

## Architecture du back
Hexagonale : `domain` (règles, sans Spring), `application` (cas d'usage, ports), `infrastructure` (REST, base, messagerie). Les dépendances vont vers le domaine. Le service reste sans état, avec sa propre base, pour s'intégrer à une architecture microservices.

## Règles métier
- Un hôpital est éligible s'il a la spécialité et au moins 1 lit libre. Le plus proche l'emporte (distance à vol d'oiseau, simplification à documenter).
- La réservation est atomique : jamais deux patients sur le dernier lit.
- Une demande répétée avec la même clé d'idempotence ne réserve qu'un lit.
- L'événement est enregistré avec la réservation (outbox), pour ne pas se perdre si Kafka est arrêté.
- Aucun hôpital éligible : réponse d'erreur explicite, sans réservation.
- Spécialités : uniquement celles des données de référence NHS. N'en invente pas.
- Cas de référence (urgence en cardiologie près de Fred Brooks, résultat attendu : Fred Brooks) :

| Hôpital | Lits | Spécialités |
|---|---|---|
| Fred Brooks | 2 | Cardiologie, Immunologie |
| Julia Crusher | 0 | Cardiologie |
| Beverly Bashir | 5 | Immunologie, Neuropathologie diagnostique |

## Exigences non négociables
- **Performance** : moins de 200 ms jusqu'à 800 req/s par instance. Évite les appels externes et les requêtes non indexées sur ce chemin.
- **Continuité** : délais maximaux, disjoncteur, sondes de santé, plusieurs instances possibles.
- **Sécurité et RGPD** : données fictives seulement, API authentifiée (JWT), HTTPS, entrées validées, position envoyée dans le corps de la requête, jamais dans l'URL ni les logs. Aucun secret dans le dépôt.
- **Tests** : unitaires, intégration, E2E. Les scénarios BDD emploient le vocabulaire métier.
- **CI/CD** : toute modification passe le pipeline, qui publie les rapports de tests.
- **Documentation** : Javadoc pour le code, Markdown pour le projet, README à jour.

## Demande-moi avant de
- modifier le contrat OpenAPI ;
- ajouter une dépendance majeure ou changer la pile ;
- t'écarter d'une règle ci-dessus (l'écart doit être justifié dans `docs/adr/`) ;
- supprimer ou désactiver un test.

Si une règle métier manque, pose la question au lieu de supposer.