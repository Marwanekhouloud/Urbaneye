package ma.urbaneye.ai.service;

import ma.urbaneye.ai.domain.AnalysisResult;
import ma.urbaneye.ai.domain.AnalysisStatus;
import ma.urbaneye.ai.dto.IncidentEvent;
import ma.urbaneye.ai.event.AnalysisResultEvent;
import ma.urbaneye.ai.publisher.AnalysisResultPublisher;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

@Service
public class IncidentAnalysisService {
    private final IncidentAnalyzer analyzer;
    private final AnalysisResultPublisher publisher;
    private final String analyzerType;

    public IncidentAnalysisService(IncidentAnalyzer analyzer, AnalysisResultPublisher publisher,
                                   @Value("${urbaneye.analyzer}") String analyzerType) {
        this.analyzer = analyzer;
        this.publisher = publisher;
        this.analyzerType = analyzerType.toUpperCase(Locale.ROOT);
    }

    public void analyze(IncidentEvent incident, String analysisId) {
        AnalysisResult result;
        try {
            result = analyzer.analyze(incident);
        } catch (RuntimeException ex) {
            throw new AnalyzerFailure(ex);
        }
        publish(incident, analysisId, result);
    }

    public void reportFailure(IncidentEvent incident, String analysisId) {
        publish(incident, analysisId, new AnalysisResult(null, null, null,
                "Échec de l’analyse automatique", AnalysisStatus.FAILED));
    }

    private void publish(IncidentEvent incident, String analysisId, AnalysisResult result) {
        UUID eventId = UUID.nameUUIDFromBytes((analysisId + ":" + result.status()).getBytes(StandardCharsets.UTF_8));
        publisher.publish(new AnalysisResultEvent(eventId, 1, incident.id(), analysisId,
                result.category(), result.severity(), result.recommendedServiceName(), result.summary(),
                result.status(), Instant.now(), analyzerType));
    }

    public static class AnalyzerFailure extends RuntimeException {
        AnalyzerFailure(Throwable cause) {
            super("Analyzer failed", cause);
        }
    }
}
