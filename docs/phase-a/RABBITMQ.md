# Exploitation RabbitMQ

Les deux services déclarent chacun la topologie complète dans un seul bean `Declarables`. Le premier qui se connecte prépare les quatre files durables, non exclusives, sans suppression automatique. Un démarrage dans l’ordre inverse reste possible. Les deux comptes doivent pouvoir déclarer ces objets. Utiliser un vhost réservé au projet.

| Échange direct durable | Clé | File durable | Consommateur |
|---|---|---|---|
| urbaneye.exchange | incident.created | incident.ai.queue | AI |
| urbaneye.exchange | incident.analysis.result | incident.analysis.result.queue | Incident |
| urbaneye.dlx | incident.ai.dlq | incident.ai.dlq | inspection humaine |
| urbaneye.dlx | incident.analysis.result.dlq | incident.analysis.result.dlq | inspection humaine |

## Compatibilité et confirmations

La file historique garde ses arguments. Aucun ajout de `x-dead-letter-exchange` sur une file déjà déclarée, aucune purge ni suppression. Les applications publient explicitement en DLQ pour exiger la même confirmation que pour un événement normal. Aucune politique RabbitMQ supplémentaire n’est nécessaire. Avant mise à jour, vérifier les types, durabilités, liaisons et droits. En cas de divergence, arrêter le déploiement, sauvegarder et planifier une migration des consommateurs sans détruire les files. Retirer les anciens consommateurs qui se contentent de journaliser.

`ConfirmedSender` envoie en mode persistant et attend un confirm corrélé. Avec `mandatory=true` et les retours activés, un ACK accompagné d’un retour ne valide pas le routage. Timeout, NACK et absence de connexion restent des échecs. L’interruption restaure le drapeau du thread. Le confirm signale l’acceptation par le broker. Seul le commit Incident établit que le résultat a été enregistré.

## Une livraison peut être répétée

1. Incident enregistre la création dans l’outbox V7. Un envoi échoué reste en base et redevient disponible après 10 secondes, sans limite de tentatives. Le planificateur est indépendant du traitement des files.
2. Le listener IA en mode AUTO termine après le confirm et le contrôle du routage du résultat. Une panne entre ce confirm et l’ACK d’entrée peut produire un doublon. La file d’entrée non acquittée suffit à relancer le calcul, sans troisième base.
3. Le listener Incident appelle un service transactionnel proxifié. PostgreSQL arbitre les livraisons concurrentes par `INSERT ... ON CONFLICT DO NOTHING` sur l’inbox. La clé logique garantit un seul effet, même si l’UUID varie. Un UUID réutilisé pour une autre demande en attente est rejeté. Les doublons et événements obsolètes sont acquittés sans mutation.
4. Le retour du proxy après commit permet l’ACK. Un conflit `@Version` annule l’insertion et provoque une nouvelle lecture. L’exécution globale est « au moins une fois » et dépend de la durabilité du broker, de PostgreSQL et de la prise en charge des DLQ.

## Décision sur erreur

| Situation | Action |
|---|---|
| JSON incorrect, champ invalide, version non prise en charge, incident absent | Envoi confirmé dans la DLQ du sens concerné dès la première tentative |
| Base temporairement indisponible, conflit optimiste, publication en échec | Traitement immédiat puis attentes de 5, 15 et 30 s avec Spring Core RetryTemplate |
| Analyseur en échec au dernier essai | Publication confirmée d’un résultat FAILED puis mise en DLQ de la création pour diagnostic |
| Publication impossible, y compris celle de FAILED | Original en DLQ, incident encore PENDING, reprise manuelle |
| Impossible de confirmer la DLQ | Arrêt du listener concerné et remise en file, réparer les droits ou la liaison et redémarrer ce service |
| NEEDS_REVIEW ou FAILED reçu et valide | État terminal enregistré, aucune tentative technique supplémentaire |

`urbaneye.messaging.max-retries` vaut 3, `delay-ms` vaut 5000, `max-delay-ms` vaut 30000 et `confirm-timeout-ms` vaut 5000 sous le même préfixe. Multiplicateur 3. Un seul mécanisme de reprise par livraison, sans attente dans le service métier. Le listener garde un message pendant le délai, avec un prefetch de 1. La limite est par livraison, un redémarrage peut réinitialiser le compteur. Cette approche convient au débit de démonstration. Prévoir des files différées si le débit augmente.

## Surveillance et rejeu

Le planificateur Incident signale chaque minute jusqu’à 20 anciens identifiants vérifiés en attente depuis plus de dix minutes. Régler la fréquence avec `urbaneye.analysis.monitor-ms`. Surveiller aussi les deux DLQ et le nombre de consommateurs. Une alerte est un signal de diagnostic, sans nouvelle publication automatique.

```sql
SELECT i.id, i.created_at, i.analysis_status, o.available_at, a.received_at
FROM incident i
LEFT JOIN incident_outbox o ON o.incident_id = i.id
LEFT JOIN analysis_inbox a ON a.incident_id = i.id
WHERE i.author_verified AND i.analysis_status = 'PENDING'
  AND i.created_at < now() - interval '10 minutes'
ORDER BY i.created_at;
```

1. Examiner la ligne, les logs, les liaisons et les consommateurs. Si l’outbox existe encore, restaurer RabbitMQ et laisser le planificateur agir.
2. Lire la DLQ avec remise en file. Examiner `x-original-key`, `x-attempts`, `x-failure`, le type, l’ID et la corrélation. Ne pas copier de description dans les logs. Un FAILED confirmé ou un résultat déjà appliqué ne requiert aucun rejeu ordinaire.
3. Réparer la cause. Pour un incident encore PENDING, republier une copie validée depuis un outil AMQP autorisé vers `urbaneye.exchange` sur sa clé initiale. Conserver les identifiants et le mode persistant. Attendre confirmation, absence de retour, puis vérifier l’inbox et la réponse API. Acquitter ensuite uniquement la copie DLQ traitée. Ne jamais vider la file.
4. Pour une création historique consommée avant la phase A sans outbox ni résultat, vérifier d’abord les files et reconstruire le JSON depuis la source autorisée. Toute nouvelle analyse d’un dossier terminal nécessite un futur protocole distinct.

Références officielles consultées pour [les confirms et retours](https://docs.spring.io/spring-amqp/reference/amqp/template.html), [le mode d’acquittement](https://docs.spring.io/spring-amqp/reference/amqp/containerAttributes.html), [la politique de reprise](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/core/retry/RetryPolicy.Builder.html) et [les contraintes de déclaration des DLX](https://www.rabbitmq.com/docs/dlx).
