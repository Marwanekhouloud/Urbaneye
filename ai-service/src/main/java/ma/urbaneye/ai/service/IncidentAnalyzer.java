package ma.urbaneye.ai.service;

import ma.urbaneye.ai.domain.AnalysisResult;
import ma.urbaneye.ai.dto.IncidentEvent;

public interface IncidentAnalyzer {
    AnalysisResult analyze(IncidentEvent incident);
}
