# Contrat et mock MedHead

`openapi.yaml` décrit l'API de demande d'urgence : spécialité, position dans le
corps, authentification Bearer JWT, réservation, erreurs et clé d'idempotence.
Les spécialités exposées sont un sous-ensemble des libellés de référence NHS;
les identifiants en majuscules sont propres à l'API. La clé est conservée pour
le principal authentifié pendant toute la durée de vie de la réservation.

## Démarrer le mock local

Python 3.9 ou plus récent suffit; le mock n'ajoute aucune dépendance au projet.
Il écoute uniquement sur localhost par défaut et conserve ses données en mémoire.
Chaque redémarrage réinitialise les lits et les clés.

```bash
python3 contract/mock_server.py
```

- Interface de démonstration : <http://localhost:8088/>
- Contrat OpenAPI : <http://localhost:8088/openapi.yaml>
- Santé du mock : <http://localhost:8088/health>
- Endpoint : `POST http://localhost:8088/api/v1/emergency-requests`

Le jeton `mock-token` sert uniquement à exercer localement le flux; aucune
validation JWT n'est effectuée. Ne pas exposer ce serveur au réseau. Le mock
utilise exclusivement les hôpitaux fictifs et les coordonnées fictives définis
dans son code.

Exemple de requête :

```bash
curl --include http://localhost:8088/api/v1/emergency-requests \
  --header 'Authorization: Bearer mock-token' \
  --header 'Content-Type: application/json' \
  --header 'Idempotency-Key: c5-demo-cardio-001' \
  --data '{"specialty":"CARDIOLOGY","location":{"latitude":51.5,"longitude":-0.1}}'
```

La première requête renvoie `201 Created` et Fred Brooks. Renvoyer exactement
la même requête avec la même clé renvoie `200 OK` et la réservation existante.
Réutiliser la clé avec un autre corps renvoie `409 Conflict`. Les lits du mock
sont décrémentés sous verrou; après épuisement des lits de cardiologie, une
nouvelle clé renvoie `404 Not Found`.

## Valider

```bash
python3 -m unittest discover -s contract/tests -v
```

Les tests analysent le YAML avec le parseur standard Ruby, contrôlent les
éléments essentiels du contrat et exercent le mock par HTTP. Cela n'installe ni
n'embarque de validateur OpenAPI tiers.

## Références de spécialités

- [NHS Data Dictionary — Main Specialty and Treatment Function Codes](https://v2.datadictionary.nhs.uk/web_site_content/pages/codes/main_specialty_and_treatment_function_codes.asp%40shownav%3D0.html) : Cardiology (320) et Clinical Immunology (313).
- [NHS Digital — NHS Occupation Code Manual, version 22.1](https://digital.nhs.uk/binaries/content/assets/website-assets/data-and-information/areas-of-interest/workforce/nhs-occupation-codes/nhs-occupation-code-manual-version-22.1_final.pdf) : Diagnostic Neuropathology (086). Ce code appartient à la nomenclature d'occupation et n'est pas présenté comme un code Main Specialty.
