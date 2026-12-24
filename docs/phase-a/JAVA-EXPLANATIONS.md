# Lire l’implémentation avec des repères .NET

## Du JSON au domaine

`IncidentEvent`, `AnalysisResult`, `AnalysisResultEvent` et `IncidentResponse` sont des **records**. Comme un record C#, ils fournissent une construction, une égalité par valeur et des accesseurs. En Java on appelle `event.incidentId()`. Les références sont finales, mais un objet mutable imbriqué resterait mutable. Ici les composants sont des types immuables. Le constructeur compact de `AnalysisResult` interdit notamment un DONE sans sévérité.

Un **enum** limite les valeurs possibles. L’état de l’analyse et celui du traitement municipal sont indépendants. `Short` accepte null, contrairement à `short`. Le contrôle de null précède donc la comparaison numérique. `Instant` représente un point dans le temps et s’échange en UTC. L’UUID du message et la clé logique ont des responsabilités différentes.

`IncidentAnalyzer` est une interface analogue à une interface C#. Le service dépend de son contrat. Spring injecte une stratégie concrète au constructeur. Ce **polymorphisme** laisse le code de publication indépendant de la classification. La liste de règles `List.of(...)` est non modifiable. Le flux `RULES.stream().filter(...).toList()` utilise une lambda pour retenir les familles correspondantes. Deux correspondances entraînent une revue, indépendamment de leur ordre. Cette opération rappelle LINQ en mémoire.

## Composants et injection

| Élément | Rôle dans UrbanEye |
|---|---|
| `@Component` | Rend le listener, l’analyseur ou le publisher détectable par Spring |
| `@Service` | Identifie un composant de la couche métier ou applicative |
| `@Configuration` et `@Bean` | Construisent les objets techniques, par exemple la topologie RabbitMQ et le convertisseur |
| `@Profile` et `@ConditionalOnProperty` | Sélectionnent le mock selon le profil et la configuration |
| `@Qualifier` | Distinguerait plusieurs objets du même type. Ici les files sont assemblées dans un seul `Declarables` et la stratégie est unique |
| `@RabbitListener` | Relie une méthode au conteneur de consommation d’une file |
| `@Scheduled` | Déclenche la publication de l’outbox et le contrôle des attentes, comme une boucle planifiée dans un BackgroundService |

L’injection par constructeur joue le rôle de l’injection ASP.NET Core. Les dépendances sont visibles et stockées dans des champs `final`. Avec un seul constructeur, `@Autowired` est facultatif. `Consumer<AnalysisResultEvent>` est un type générique typé à la compilation, proche de `Action<T>`. Il permet au gestionnaire de livraison d’appeler une opération sans connaître les règles métier.

## Frontière transactionnelle

`IncidentRepository` étend `JpaRepository<Incident, Long>`. Le premier paramètre indique l’entité et le second le type de sa clé. `findById` renvoie un `Optional<Incident>`. L’appel `orElseThrow` définit explicitement le sort d’une cible absente. Le Repository masque les opérations courantes sur les entités.

JPA définit le contrat ORM et Hibernate l’implémente. Comme le suivi d’Entity Framework Core, le contexte de persistance détecte les changements d’une entité chargée. `Incident.applyAnalysis` encapsule la mutation. L’absence de setters publics empêche la messagerie de remplacer librement l’affectation. Une entité gérée est synchronisée au flush, même sans nouvel appel à `save`.

`JdbcTemplate` joue un rôle proche de Dapper ou ADO.NET pour le SQL paramétré. L’outbox constitue un exemple de DAO spécialisé. Pour l’inbox, le service utilise directement une instruction atomique. Deux transactions peuvent lire PENDING, mais PostgreSQL arbitre l’unicité au moment de l’insertion. Un test préalable d’existence seul serait insuffisant.

Le listener appelle une instance de service entourée par un **proxy Spring**. Celui-ci ouvre la transaction avant `apply`, puis valide JPA et JDBC sur la même source de données avant de rendre la main. Une exception non contrôlée provoque le rollback. Un appel interne via `this` contournerait ce proxy. Chaque tentative doit donc repasser par le service injecté.

`@Version` fonctionne comme un jeton de concurrence EF Core. Si une autre transaction affecte le dossier après sa lecture, la mise à jour avec l’ancienne version échoue. La transaction annule aussi le marqueur d’inbox. L’essai suivant recharge la décision humaine. Le test `competingWriteRollsBackMarkerAndAllowsRetry` force cet entrelacement avec deux transactions.

## Deux confirmations distinctes

Spring AMQP encapsule les canaux et callbacks que l’on manipulerait avec RabbitMQ.Client. `RabbitTemplate` envoie un message déjà sérialisé avec Jackson 3. Le convertisseur entrant laisse passer les octets. Le décodage se fait dans `DeliveryHandler` afin qu’un JSON invalide atteigne la procédure DLQ.

La future de `CorrelationData` donne au producteur le résultat de la publication. Une interruption pendant `get` doit restaurer le drapeau via `Thread.currentThread().interrupt()` afin que l’arrêt du listener soit respecté. Une expiration laisse l’issue incertaine. Le consommateur acquitte séparément la livraison après succès. Les exceptions techniques déclenchent des reprises bornées et les données invalides rejoignent l’échange de rejet puis la file de quarantaine.

L’outbox protège la création avant envoi. L’inbox rend les effets répétés idempotents après livraison. Entre ces deux moments, l’API peut encore afficher PENDING. C’est la cohérence éventuelle. La [procédure de reprise](RABBITMQ.md) détaille les pannes possibles et le rôle des opérateurs.
