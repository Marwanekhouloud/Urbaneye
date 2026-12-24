# Passage à la phase B

Le point d’extension est `IncidentAnalyzer.analyze(IncidentEvent)`. Le mock est sélectionné par défaut en profil local, dev, test ou default et émet un avertissement. Les profils prod et production l’excluent. Si aucun analyseur n’est disponible, le démarrage échoue explicitement. En déploiement, fixer systématiquement le profil et le type.

1. Ajouter une stratégie Ollama et son client uniquement pendant la phase B. Sélectionner exactement une implémentation avec `urbaneye.analyzer`. Le contrat exige un type en majuscules après normalisation.
2. Encadrer le temps de réponse, la taille des entrées et les ressources du modèle. Distinguer indisponibilité technique et incertitude métier. Conserver une seule politique de reprise au niveau du listener.
3. Valider une sortie structurée avec les catégories, notes et limites de la v1 avant de construire `AnalysisResult`. Ne jamais déléguer au modèle la création des identifiants, la ville, les droits ou l’affectation. Contrôler les résumés avant affichage.
4. Constituer des cas de référence français et évaluer faux positifs, ambiguïtés, latence et besoin de revue humaine. Rejouer les tests du contrat, du broker et du parcours Gateway avec la nouvelle stratégie.
5. Pour une réanalyse volontaire, créer une nouvelle demande versionnée côté Incident, persister sa clé attendue et la publier via une outbox adaptée aux demandes multiples. Comparer cette clé au retour avant tout changement. Ne jamais effacer l’inbox pour forcer un rejeu.
6. Si des images deviennent nécessaires, prévoir un événement compatible portant des références autorisées et temporaires. Définir les règles de confidentialité et de rétention avant d’ajouter du stockage.

Aucun modèle, client IA ni traitement d’image n’est installé par cette phase. Les anciennes propriétés Ollama du projet ne sont pas lues. La bascule vers un modèle réel nécessitera ses propres tests.
