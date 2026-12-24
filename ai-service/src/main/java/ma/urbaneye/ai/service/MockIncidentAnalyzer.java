package ma.urbaneye.ai.service;

import ma.urbaneye.ai.domain.AnalysisResult;
import ma.urbaneye.ai.domain.AnalysisStatus;
import ma.urbaneye.ai.domain.IncidentCategory;
import ma.urbaneye.ai.dto.IncidentEvent;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import static ma.urbaneye.ai.domain.IncidentCategory.*;

@Component
@Profile("(default | local | dev | test) & !prod & !production")
@ConditionalOnProperty(name = "urbaneye.analyzer", havingValue = "mock")
public class MockIncidentAnalyzer implements IncidentAnalyzer {
    private record Rule(IncidentCategory category, int severity, String service, String summary, Pattern keywords) {
        Rule(IncidentCategory category, int severity, String service, String summary, String words) {
            this(category, severity, service, summary, Pattern.compile("\\b(?:" + words + ")\\b"));
        }
    }

    private static final List<Rule> RULES = List.of(
            new Rule(ROAD_DAMAGE, 3, "Voirie", "Chaussée dégradée",
                    "nids? de poules?|niddepoule|trou sur la route|chaussee degradee|route abimee"),
            new Rule(PUBLIC_LIGHTING, 2, "Éclairage public", "Défaut d’éclairage",
                    "lampadaires?|reverberes?|eclairage public"),
            new Rule(WASTE, 2, "Propreté", "Déchets signalés", "dechets?|ordures?|poubelles?"),
            new Rule(WATER_LEAK, 3, "Eau et assainissement", "Fuite d’eau",
                    "fuites? d ?eau|fuite eau|canalisation cassee"),
            new Rule(SEWAGE, 3, "Eau et assainissement", "Problème d’assainissement",
                    "egouts?|eaux usees"),
            new Rule(GREEN_SPACES, 3, "Espaces verts", "Végétation à vérifier", "arbres?|branches?"),
            new Rule(FIRE, 5, null, "Incendie à vérifier", "incendies?|feu|flammes?")
    );
    private static final Pattern MAJOR = Pattern.compile("\\b(grand[e]?s?|important[e]?s?|dangereu[xs]e?|bloque)\\b");

    public MockIncidentAnalyzer() {
        LoggerFactory.getLogger(getClass()).warn("Mock analyzer active for local development and tests only");
    }

    @Override
    public AnalysisResult analyze(IncidentEvent incident) {
        String text = Normalizer.normalize(incident.description(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ");
        var matches = RULES.stream().filter(rule -> rule.keywords().matcher(text).find()).toList();
        if (matches.size() != 1) {
            return new AnalysisResult(UNKNOWN, null, null,
                    matches.isEmpty() ? "Catégorie indéterminée" : "Plusieurs catégories possibles",
                    AnalysisStatus.NEEDS_REVIEW);
        }
        Rule match = matches.getFirst();
        int severity = match.severity() + (MAJOR.matcher(text).find() ? 1 : 0);
        return new AnalysisResult(match.category(), (short) Math.min(5, severity), match.service(), match.summary(),
                match.service() == null ? AnalysisStatus.NEEDS_REVIEW : AnalysisStatus.DONE);
    }
}
