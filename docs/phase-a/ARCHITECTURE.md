# UrbanEye AI · Phase A

Le client soumet un signalement, reçoit immédiatement son identifiant puis relit la liste paginée. La Gateway (`api-gatway` dans le dépôt) route les requêtes et gère CORS. Identity émet les JWT RSA et Incident vérifie localement signature, émetteur, audience, rôles et périmètre de ville. Aucune requête HTTP ne relie Incident et AI.

```mermaid
flowchart LR
    C[Citoyen / client API] --> G[API Gateway 8080]
    G --> I[Identity 8081]
    I --> ID[(identity_db)]
    G --> S[Incident 8082]
    S --> DB[(incident_db + outbox + inbox)]
    S -->|incident.created| Q[incident.ai.queue]
    Q --> A[AI 8083 / MockIncidentAnalyzer]
    A -->|incident.analysis.result| R[incident.analysis.result.queue]
    R --> S
    A -->|urbaneye.dlx| D[incident.ai.dlq]
    S -->|urbaneye.dlx| E[incident.analysis.result.dlq]
```

Les deux clés métier passent par le même échange direct `urbaneye.exchange`. Les flèches DLQ représentent les rejets après validation ou épuisement des tentatives. Voir [topologie et reprise](RABBITMQ.md).

## Une création de bout en bout

```mermaid
sequenceDiagram
    actor C as Client
    participant G as Gateway
    participant I as Identity
    participant S as Incident
    participant P as PostgreSQL incident_db
    participant B as RabbitMQ
    participant A as AI
    C->>G: Inscription puis connexion
    G->>I: /api/v1/auth/register puis login
    I-->>G: JWT RSA
    G-->>C: Jetons
    C->>G: GET villes actives et catalogue municipal
    G->>I: /api/v1/cities/active
    G->>S: /api/municipal-services
    C->>G: POST /api/incidents avec Bearer
    G->>S: Requête authentifiée
    S->>S: Vérifier JWT, rôle et ville
    S->>P: Transaction incident + historique + outbox
    P-->>S: Commit
    S-->>G: 201 REPORTED, PENDING
    G-->>C: 201 + id
    S->>P: Sélection outbox FOR UPDATE SKIP LOCKED
    S->>B: incident.created
    alt Confirmation et routage
        B-->>S: Confirm positif sans retour
        S->>P: Supprimer la ligne et valider
    else Échec ou doute
        S->>P: Différer de 10 s
    end
    B->>A: Livraison de la création
    A->>A: Décoder, valider et analyser
    A->>B: incident.analysis.result
    B-->>A: Confirm positif sans retour
    A-->>B: ACK création
    B->>S: Livraison du résultat
    S->>P: Transaction inbox + mise à jour avec version
    P-->>S: Commit ou doublon sans effet
    S-->>B: ACK résultat
    C->>G: GET /api/incidents
    G->>S: Recherche filtrée
    S-->>G: Page enrichie
    G-->>C: content avec analyse
```

La séquence montre une exécution possible. Le broker peut livrer avant que le producteur reçoive sa confirmation. La valeur renvoyée par le POST reste un instantané. Le client recherche son identifiant dans `content` et borne son attente.

## Données et responsabilités

- V7 reste inchangée. Le planificateur lit au plus 25 publications par passage. La transaction existante conserve le verrou sur une ligne pendant la confirmation. Le délai de confirmation limite cette attente. Les traitements IA et l’application du résultat ne partagent aucune transaction distante.
- V8 ajoute à `incident` les colonnes nullables `analysis_id`, `analysis_summary`, `recommended_service_name`, `analyzed_at` et `analyzer_type`. Le contrôle SQL ne touche pas les anciennes lignes sans identifiant. Il encadre les états finaux et la sévérité de 1 à 5. L’index partiel sur `created_at` sert à repérer les attentes longues des auteurs vérifiés.
- `analysis_inbox` conserve la clé logique primaire, l’UUID de transport unique, la clé étrangère indexée vers l’incident et l’heure de réception. L’insertion JDBC et la mise à jour JPA partagent le même commit PostgreSQL. Un conflit de version annule les deux. Hibernate reste en mode `validate`.
- Le catalogue V2/V3 est global. L’entité annonce un nom unique, mais V2 ne crée pas cette contrainte. Un seul nom correspondant est accepté. La recommandation est un instantané textuel validé. Il reste lisible après renommage et après fermeture de la session JPA. Un nom inconnu ou ambigu est écarté et entraîne une revue.
- L’affectation effective reste la relation `municipal_service_id`. Seule l’action municipale autorisée la modifie. L’analyse ne touche ni à la ville, ni à l’auteur, ni au statut métier, ni à l’historique. Un dossier résolu peut recevoir son premier résultat sans réouverture.

[Contrats](EVENT-CONTRACTS.md) · [Tests](TESTING.md) · [Java et Spring](JAVA-EXPLANATIONS.md) · [Suite](PHASE-B-HANDOVER.md)
