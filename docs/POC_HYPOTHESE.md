# Hypothèse et mesures de la PoC MedHead

## Hypothèse

Pour une demande d'urgence contenant une spécialité et une position, MedHead peut identifier l'hôpital éligible le plus proche (spécialité disponible et au moins un lit libre), puis enregistrer la réservation. Cette automatisation doit fournir un acheminement correct dans au moins 90 % des cas évalués, répondre en moins de 200 ms sous une charge de 800 requêtes par seconde et contribuer de façon mesurable au parcours de prise en charge de 12 minutes.

La distance est calculée à vol d'oiseau, conformément à la simplification métier. Les essais utilisent exclusivement des données fictives. Il s'agit d'une hypothèse à tester, pas d'un résultat acquis.

## Protocole de mesure

| Critère | Méthode | Indicateurs et règle de réussite |
|---|---|---|
| **Latence < 200 ms à 800 req/s par instance** | Exécuter un essai de charge Gatling contre une instance, avec les mêmes ressources et paramètres que l'environnement visé, des données fictives représentatives et un plateau maintenu à 800 req/s. Mesurer le temps entre l'envoi de la requête et la réception complète de la réponse. Répéter l'essai et conserver sa configuration, la version testée et les résultats bruts. | Rapporter le débit réellement tenu, les erreurs, ainsi que p50, p95, p99 et maximum. La règle proposée pour rendre le seuil exploitable est **p95 < 200 ms** pendant le plateau ; faire valider ce percentile par le comité d'architecture avant le verdict. |
| **Au moins 90 % de bon acheminement** | Rejouer un jeu de scénarios étiquetés, construit à partir des hôpitaux, spécialités, lits disponibles et positions fictifs. Pour chaque scénario, calculer le résultat attendu avec la règle métier : hôpital éligible le plus proche, ou absence d'hôpital si aucun n'est éligible. Comparer le résultat de l'API à cette référence. | `cas correctement acheminés / cas évalués × 100`. Inclure les cas sans hôpital éligible au dénominateur ; ils ne sont corrects que si l'API ne réserve aucun lit et retourne l'erreur métier prévue. Réussite : **≥ 90 %**. Publier le nombre de cas et les erreurs par type. |
| **Part système des 12 minutes** | Instrumenter la requête avec des horodatages de trace, depuis sa réception par l'API jusqu'à la confirmation de la réservation. Utiliser des données fictives et ne placer ni position ni donnée personnelle dans les traces. | `latence requête → réservation confirmée / 720 s × 100`. Rapporter aussi la latence en millisecondes et ses percentiles. La borne de fin correspond à la réservation confirmée ; les étapes humaines ou externes ne sont pas incluses dans la latence système. |

## État et limites

Le dépôt ne contient actuellement que l'endpoint de santé `GET /api/v1/health` : le flux de sélection, de réservation et d'événement n'est pas encore implémenté. Il n'existe pas non plus de contrat `contract/openapi.yaml`, de jeu de scénarios d'acheminement ni de configuration Gatling. Les méthodes ci-dessus décrivent donc les mesures à réaliser lorsque le parcours métier sera disponible ; aucun résultat de performance ou de justesse n'est revendiqué ici.

Le seuil de latence est interprété provisoirement au p95 et doit être validé par le comité d'architecture avant le verdict final de conformité.
