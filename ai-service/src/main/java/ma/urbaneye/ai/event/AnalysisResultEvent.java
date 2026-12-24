package ma.urbaneye.ai.event;

import com.fasterxml.jackson.annotation.JsonFormat;
import ma.urbaneye.ai.domain.AnalysisStatus;
import ma.urbaneye.ai.domain.IncidentCategory;

import java.time.Instant;
import java.util.UUID;

public record AnalysisResultEvent(UUID eventId, Integer eventVersion, Long incidentId, String analysisId,
                                  IncidentCategory category, Short severity, String recommendedServiceName,
                                  String summary, AnalysisStatus analysisStatus,
                                  @JsonFormat(shape = JsonFormat.Shape.STRING) Instant analyzedAt,
                                  String analyzerType) {
}
