# Contrats JSON

Les deux services compilent indépendamment. Les échanges utilisent des octets JSON UTF-8 persistants et le type `application/json`. Aucun JWT, aucune clé, aucun champ JPA ne traverse le broker. La description peut contenir des données personnelles. Limiter l’accès aux files et aux DLQ.

## incident.created

```json
{"incidentId":7,"description":"Grand nid-de-poule sur la route","category":null}
```

Identifiant strictement positif et description non blanche. La catégorie historique est facultative et ne dicte pas le résultat. Le producteur fixe `messageId` et `correlationId` à `incident.created:7`. Le consommateur reconstruit cette clé pour les publications anciennes sans identifiant. Il rejette tout identifiant du même format qui contredit le corps.

## incident.analysis.result · version 1

Exemple de contrat commun aux deux fichiers de test `src/test/resources/result-v1.json`. Les identifiants et dates sont illustratifs.

```json
{"eventId":"b8425ead-32e4-42e8-b589-2e45cb783eab","eventVersion":1,"incidentId":7,
"analysisId":"incident.created:7","category":"ROAD_DAMAGE","severity":4,"recommendedServiceName":"Voirie",
"summary":"Chaussée dégradée","analysisStatus":"DONE","analyzedAt":"2026-12-20T15:30:00Z","analyzerType":"MOCK"}
```

- `analysisId` désigne la demande logique. La version actuelle attend uniquement `incident.created:<id>` sur un dossier PENDING. Un autre identifiant est obsolète. La date UTC sert à l’affichage et ne détermine jamais la priorité.
- `eventId` est un UUID de transport reproductible dérivé de la demande et du statut. Il devient le `messageId` AMQP. La corrélation reprend la clé logique. Une republication avec un autre UUID ne change pas le résultat déjà appliqué.
- Version entière 1, statut terminal, UUID, date ISO UTC, résumé non vide de 500 caractères maximum et type d’analyseur de 1 à 40 caractères sont requis. DONE exige une catégorie connue et une sévérité de 1 à 5. FAILED autorise des champs de classification nuls. NEEDS_REVIEW accepte une information partielle. Aucun résultat ne remet un incident en PENDING.
- Les catégories autorisées figurent dans les deux enums `IncidentCategory`. OTHER est réservé aux cas classables hors catalogue. UNKNOWN exprime l’incertitude. La recommandation facultative est limitée à 100 caractères. En cas de service introuvable ou ambigu, l’API renvoie `recommendedMunicipalService=null` et demande une revue.
- La réponse existante conserve `municipalServiceId`, `category`, `severity` et `analysisStatus`. Elle ajoute `analysisId`, `analysisSummary`, `recommendedMunicipalService`, `analyzedAt` et `analyzerType`.

## Règles du mock

Normalisation Unicode, minuscules, retrait des accents et séparation des mots par espaces. Chaque famille compte une fois. Aucune famille ou plusieurs familles conduisent à UNKNOWN et NEEDS_REVIEW, sans note. Un qualificatif de taille, danger ou blocage reconnu ajoute un point, plafonné à 5.

| Exemple | Catégorie | Base | Service V3 |
|---|---|---:|---|
| Nid-de-poule | ROAD_DAMAGE | 3 | Voirie |
| Lampadaire en panne | PUBLIC_LIGHTING | 2 | Éclairage public |
| Accumulation de déchets | WASTE | 2 | Propreté |
| Fuite d’eau | WATER_LEAK | 3 | Eau et assainissement |
| Égout bouché | SEWAGE | 3 | Eau et assainissement |
| Arbre tombé | GREEN_SPACES | 3 | Espaces verts |
| Incendie | FIRE | 5 | Aucun, revue humaine |

Ces règles de démonstration ignorent notamment les négations et le contexte. Elles ne permettent aucune évaluation d’urgence.
