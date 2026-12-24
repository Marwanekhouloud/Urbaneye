# Démarrage et validation sous Windows

## Préparation IntelliJ

Ouvrir les quatre projets Maven avec un JDK 21. Chaque configuration Spring Boot utilise le dossier de son module comme répertoire de travail. Dans **Run → Edit Configurations → Modify options → Environment variables**, ajouter les variables séparément, sans les inscrire dans Git ni partager la configuration contenant les secrets.

| Module | Port | Variables |
|---|---:|---|
| identity-service | 8081 | `DB_PASSWORD`, `JWT_PRIVATE_KEY`, `JWT_PUBLIC_KEY`. `DB_URL` et `DB_USERNAME` permettent de remplacer les valeurs locales |
| backend | 8082 | `DB_PASSWORD`, `JWT_PUBLIC_KEY`, `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD` |
| ai-service | 8083 | `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD`, `SPRING_PROFILES_ACTIVE=local`, `ANALYZER_TYPE=mock` |
| api-gatway | 8080 | Valeurs locales par défaut. Variables facultatives `IDENTITY_URL`, `INCIDENT_URL`, `FRONTEND_ORIGIN` |

Les clés JWT sont des URI de ressources PEM, par exemple `file:C:/UrbanEye/keys/public.pem`. Les deux services doivent lire la même clé publique. Seul Identity utilise la privée. Les valeurs par défaut visent `../secrets/jwt/`. Éviter une capture d’écran contenant ces variables. Remplacer tout secret déjà exposé.

1. Démarrer PostgreSQL. Créer deux bases distinctes (`identity_db`, `incident_db` par défaut) et autoriser Flyway à migrer les schémas. Pour les tests, remplacer dans chaque configuration `SPRING_DATASOURCE_URL` par une URL JDBC dédiée, par exemple `jdbc:postgresql://127.0.0.1:5432/incident_test`, et renseigner `SPRING_DATASOURCE_USERNAME`. Ne jamais pointer les deux modules sur la même base.
2. Démarrer RabbitMQ. Les deux services de messagerie utilisent le même broker avec `RABBITMQ_HOST` et `RABBITMQ_PORT` (localhost, 5672) et le même vhost. Pour isoler les essais, définir `SPRING_RABBITMQ_VIRTUAL_HOST` sur un vhost de test précréé avec les droits appropriés ou démarrer un broker temporaire.
3. Démarrer Identity puis Incident, AI et la Gateway. Contrôler les migrations et la présence d’un consommateur sur chacune des deux files principales. L’avertissement du mock est attendu. Aucun modèle n’est requis.
4. Identity initialise les rôles mais ne fournit aucune ville. Utiliser une ville créée par l’administrateur ou, **uniquement dans identity_test**, ajouter une donnée de test après migration.

```sql
INSERT INTO cities (name, code, region)
VALUES ('TestCity', 'TST', 'Test') ON CONFLICT (code) DO NOTHING;
```

## Tests reproductibles

Depuis PowerShell 7, à la racine du dépôt, injecter les mêmes variables que dans IntelliJ. Les configurations IntelliJ ne sont pas exportées vers le terminal. Définir `TEST_IDENTITY_URL` et `TEST_INCIDENT_URL` avec les deux URL JDBC de test et utiliser le compte de test adéquat pour chaque module. Arrêter les JAR locaux avant de reconstruire leur dossier target sous Windows.

```powershell
if (!$env:TEST_IDENTITY_URL -or !$env:TEST_INCIDENT_URL -or
    $env:TEST_IDENTITY_URL -eq $env:TEST_INCIDENT_URL) { throw "Deux bases de test requises" }
foreach ($module in 'identity-service','backend','ai-service','api-gatway') {
    $env:SPRING_DATASOURCE_URL = if ($module -eq 'identity-service') {
        $env:TEST_IDENTITY_URL
    } else { $env:TEST_INCIDENT_URL }
    Push-Location $module
    try {
        .\mvnw.cmd -B -ntp clean verify
        if ($LASTEXITCODE) { throw "Échec Maven dans $module" }
    } finally { Pop-Location }
}
```

Les tests de contexte désactivent les listeners et les tests Incident neutralisent le planificateur afin de ne pas traiter de vrais signalements. PostgreSQL reste nécessaire. Les tests de concurrence utilisent deux transactions indépendantes et nettoient uniquement leur propre incident. Les fixtures des deux modules doivent rester identiques.

Après redémarrage des applications sur l’environnement de test, exécuter le script suivant. Il crée un citoyen et quatre signalements persistants. Il utilise un JWT réel, vérifie HTTP 401 sans authentification, les villes et services, HTTP 201, l’historique, la page relue avec une limite de 60 secondes, le renouvellement et la déconnexion.

```powershell
.\docs\phase-a\Smoke-Test.ps1 -Port 8080 -IsolatedTest
```

## Exercices de panne sur infrastructure jetable

Ne jamais effectuer ces opérations sur une file partagée. Utiliser les [contrats](EVENT-CONTRACTS.md) et la [procédure de reprise](RABBITMQ.md). Capturer les compteurs avant chaque injection et attendre un changement borné plutôt que de supposer la fin du traitement.

| Manipulation | Contrôle |
|---|---|
| Republier la création puis un résultat avec le même analysisId et un nouvel UUID | Journal DUPLICATE, une seule ligne inbox et version inchangée |
| Remplacer la clé par une ancienne demande | Journal STALE, état préservé |
| Publier un JSON tronqué sur chacune des clés | Une copie en DLQ par sens, x-attempts = 1 |
| Renvoyer le résultat avec severity = 6 puis eventVersion = 2 | Deux nouvelles copies dans la DLQ retour, aucune mutation |
| Arrêter AI puis créer un incident | File aller non vide, outbox vidée après confirmation |
| Arrêter Incident puis relancer AI | File retour non vide, dossier toujours PENDING. Redémarrer Incident et vérifier l’application |
| Retirer temporairement la seule liaison de retour sur le broker jetable puis créer un incident | Retour obligatoire détecté, quatre essais, création en DLQ, dossier PENDING. Rétablir la liaison même si le contrôle échoue et rejouer une copie |
| Arrêter RabbitMQ pendant une création | Ligne outbox avec available_at différé. Rétablir RabbitMQ et vérifier le passage à DONE et la suppression de la ligne |
| Affectation, progression, résolution et conflit de version | Tests PostgreSQL de AnalysisIntegrationTests et contrôle des autorisations dans IncidentServiceApplicationTests |

```sql
SELECT i.id, i.version, i.status, i.analysis_status, i.category, i.severity,
       (SELECT count(*) FROM status_history h WHERE h.incident_id=i.id) AS history,
       (SELECT count(*) FROM incident_outbox o WHERE o.incident_id=i.id) AS pending,
       (SELECT count(*) FROM analysis_inbox a WHERE a.incident_id=i.id) AS received
FROM incident i ORDER BY i.id DESC LIMIT 10;
```

## Résultats de la validation locale

JDK Temurin 21, quatre wrappers Maven, PostgreSQL 18.6 et RabbitMQ 4.4.2 avec Erlang 27, deux bases temporaires, clés RSA éphémères. Les ports HTTP étaient 57480 à 57483. Docker Desktop ne démarrait pas. Le test a utilisé des binaires locaux isolés, le profil par défaut pour le mock et des attentes réduites à 300, 900 et 900 ms pour les reprises du listener. L’outbox a conservé son report de 10 secondes.

| Module | Tests réussis | Échecs / ignorés |
|---|---:|---:|
| identity-service | 1 | 0 / 0 |
| api-gatway | 1 | 0 / 0 |
| backend | 23 | 0 / 0 |
| ai-service | 22 | 0 / 0 |

Les quatre builds ont réussi. Les deux fixtures JSON étaient identiques. Les 47 tests Maven incluent les tests de contexte. Les essais HTTP et de panne suivants ont été exécutés séparément.

- Incidents 38 à 41, HTTP 201 puis voirie 4, éclairage 2, déchets 2 et UNKNOWN en revue. Une ligne d’historique et d’inbox par dossier, zéro en outbox, statut REPORTED.
- Incident 42, deux livraisons classées DUPLICATE et une STALE. Version restée à 1, sévérité 4 et une seule ligne inbox. Les JSON tronqués aller et retour, la note 6 et la version 2 ont rejoint leur DLQ dès le premier essai. Un premier essai avait révélé une conversion JSON trop précoce côté Incident. Le passage en octets bruts a été validé par le rejeu et des tests de régression.
- Incident 43, AI arrêté puis relancé pendant l’arrêt d’Incident. Les deux files ont conservé successivement les messages. Après redémarrage, DONE, version 1 et une ligne inbox.
- Incident 44, liaison retour absente. Quatre erreurs UNROUTABLE, entrée en DLQ, statut PENDING. Rejeu après réparation, DONE.
- Incident 45, arrêt réel de l’application RabbitMQ, outbox conservée, reprise et DONE après redémarrage du broker.

NACK, expiration de confirmation et échec terminal du moteur ont été provoqués par des doubles de test. Le conflit d’écriture a été testé avec deux transactions PostgreSQL. L’indisponibilité simultanée de la DLQ et du traitement, les tests de charge, le basculement d’un cluster et l’interface Angular n’ont pas été testés.
