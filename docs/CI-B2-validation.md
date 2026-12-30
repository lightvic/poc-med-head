# B2 — Validation CI backend

Date : 2026-12-29

## Pipeline

Le workflow [Backend CI](../.github/workflows/backend-ci.yml) s'exécute sur
chaque push. Il configure Java 21, lance `mvn --batch-mode
--no-transfer-progress -f back/pom.xml verify`, puis publie les rapports
Surefire et JaCoCo comme artefact GitHub Actions pendant 14 jours. JaCoCo écrit
le rapport HTML dans `back/target/site/jacoco/`.

Un test JUnit Jupiter couvre la délégation du cas santé au fournisseur. Le
rapport JaCoCo et le rapport Surefire sont à consulter dans l'artefact
`backend-test-and-coverage-reports` après l'exécution du workflow.

## Vérifications locales

- XML de `back/pom.xml` : valide.
- Syntaxe YAML du workflow : valide avec Ruby/Psych.
- `git diff --check` : réussi.
- Tests statiques du contrat OpenAPI : 5 réussis.
- `mvn --batch-mode --no-transfer-progress -Dmaven.repo.local=/private/tmp/medhead-maven-repository -f back/pom.xml verify` : bloqué avant compilation. Le plugin JaCoCo 0.8.16 n'est pas en cache et Maven Central est inaccessible depuis l'environnement (`Could not transfer artifact`).
- Suite complète du contrat : 5 tests statiques réussis; 4 tests HTTP n'ont pas pu ouvrir de socket (`PermissionError: Operation not permitted`).
- `actionlint` n'est pas installé. Aucun linter Maven n'est configuré.

Le workflow n'a pas été exécuté sur GitHub pendant cette validation. La création
des artefacts et la réussite du build restent à confirmer par le premier push.

## Nouvelle tentative

2026-12-29 : `mvn verify` échoue encore avant compilation, car Maven Central ne
résout pas `jacoco-maven-plugin:0.8.16`. La suite complète du contrat reproduit
les quatre erreurs de socket précédentes; les cinq tests statiques passent.
Les vérifications XML, YAML et `git diff --check` passent de nouveau.

## Validation avec accès réseau Maven

Après autorisation réseau pour le processus Maven, `mvn --batch-mode
--no-transfer-progress -f back/pom.xml verify` réussit avec le dépôt local
standard : Maven télécharge les artefacts depuis Central, le test
`GetServiceHealthServiceTest` passe (1/1), le JAR est empaqueté et JaCoCo génère
le rapport HTML. Le rapport local est `../back/target/site/jacoco/index.html`.

L'environnement d'exécution habituel du bac à sable bloque la résolution DNS et
l'accès aux fichiers de verrou dans `~/.m2`; ce blocage est extérieur au POM et
au service Maven Central. Il faut autoriser l'accès réseau pour chaque
exécution Maven dans ce bac à sable. Aucun proxy ou miroir n'a été ajouté au
dépôt.

## Revalidation locale

2026-12-29 : `mvn --batch-mode --no-transfer-progress
-Dmaven.repo.local=/private/tmp/medhead-maven-repository -f back/pom.xml verify`
réussit : 7 tests exécutés, 0 échec, 0 erreur, 0 test ignoré. Maven produit
les rapports Surefire et JaCoCo (`back/target/site/jacoco/index.html`). Le POM
est un XML valide, le workflow est un YAML valide et `git diff --check` passe.
Le premier essai Maven utilisant `~/.m2` a échoué sur un verrou d'accès au
cache; le dépôt isolé évite ce blocage.

Swagger UI répond 200 sur `http://127.0.0.1:49237/swagger-ui.html` et le rapport
JaCoCo répond 200 sur `http://127.0.0.1:49238/index.html`. `actionlint` et la
commande `gh` ne sont pas installés. Aucun run GitHub Actions n'a donc été
consulté; la création d'artefacts distants reste à confirmer et B2 reste
décochée jusqu'à cette vérification.
