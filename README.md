# poc-med-head
Poc pour med-head

Le projet ce découpera en 2 dossier :

    - Le premier sera toute l'architecture back-end en JAVA, qui sera q'une api REST

    - Le second en react qui sera le front qui permettra de présenter les données renvoyer par le back

## Backend et Swagger UI en local

Le backend utilise PostgreSQL pour l'inventaire, les réservations, les clés
d'idempotence et l'outbox transactionnelle. Un worker publie les entrées de
l'outbox vers Kafka; une indisponibilité Kafka laisse les événements en attente.
Les hôpitaux fictifs de référence sont insérés au premier démarrage sans réinitialiser
les lits lors des démarrages suivants.

Configurez les accès par variables d'environnement (aucun secret n'est stocké dans
le dépôt) :

```bash
export MEDHEAD_DATABASE_URL='jdbc:postgresql://localhost:5432/medhead'
export MEDHEAD_DATABASE_USERNAME='medhead'
export MEDHEAD_DATABASE_PASSWORD='…'
export KAFKA_BOOTSTRAP_SERVERS='localhost:9092'
export JWT_ISSUER_URI='https://identity.example/issuer'
export JWT_JWK_SET_URI='https://identity.example/.well-known/jwks.json'
SPRING_PROFILES_ACTIVE=local mvn -f back/pom.xml spring-boot:run
```

Ouvrez ensuite <http://localhost:8080/swagger-ui.html>. Swagger UI affiche le
contrat canonique `contract/openapi.yaml`, servi localement sur `/openapi.yaml`.
Le profil `local` lie le serveur à `127.0.0.1`; sans ce profil, Swagger UI et les
points `/v3/api-docs` sont désactivés. Vous pouvez définir `SERVER_PORT` pour
choisir un autre port. L'endpoint de réservation exige un Bearer JWT dont la
signature, l'émetteur et les dates sont vérifiés avec le JWK Set configuré. Si
`JWT_ISSUER_URI` ou `JWT_JWK_SET_URI` manque, l'API refuse tous les jetons.
La configuration standard impose HTTPS; configurez `SERVER_SSL_KEY_STORE` et
`SERVER_SSL_KEY_STORE_PASSWORD` depuis le gestionnaire de secrets du déploiement.
Le profil `local` désactive TLS et lie le serveur à la boucle locale. La CI analyse
les dépendances du backend avec OSV-Scanner et publie les résultats SARIF dans Code
Scanning; les vulnérabilités détectées font échouer le workflow.

Exemple de requête :

```bash
curl --include http://localhost:8080/api/v1/emergency-requests \
  --header "Authorization: Bearer $ACCESS_TOKEN" \
  --header 'Content-Type: application/json' \
  --header 'Idempotency-Key: c5-demo-cardio-001' \
  --data '{"specialty":"CARDIOLOGY","location":{"latitude":51.5,"longitude":-0.1}}'
```

Avec les données de référence, la première réservation renvoie `201 Created`
pour Fred Brooks. La répétition avec le même principal, la même clé et le même
corps renvoie `200 OK`; une autre demande avec cette clé renvoie `409 Conflict`.
Les tests d'intégration PostgreSQL démarrent une base jetable avec Testcontainers,
ils nécessitent Docker :

```bash
mvn --batch-mode --no-transfer-progress -f back/pom.xml verify
```

