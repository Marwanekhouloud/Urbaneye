package ma.urbaneye.incident.incident;

import java.time.Instant;

public record IncidentResponse(
        Long id, String title, String description, Double latitude, Double longitude,
        String address, IncidentStatus status, AnalysisStatus analysisStatus,
        String category, Short severity, Instant createdAt, Long cityId, Long municipalServiceId,
        String analysisSummary, String recommendedMunicipalService, Instant analyzedAt,
        String analysisId, String analyzerType
) {
    public static IncidentResponse from (Incident i){
        return new IncidentResponse(
                i.getId(), i.getTitle(), i.getDescription(), i.getLatitude(), i.getLongitude(),
                i.getAddress(), i.getStatus(), i.getAnalysisStatus(), i.getCategory(),
                i.getSeverity(), i.getCreatedAt(), i.getCityId(),
                i.getMunicipalService() == null ? null : i.getMunicipalService().getId(),
                i.getAnalysisSummary(), i.getRecommendedServiceName(), i.getAnalyzedAt(),
                i.getAnalysisId(), i.getAnalyzerType()
        );
    }
}
