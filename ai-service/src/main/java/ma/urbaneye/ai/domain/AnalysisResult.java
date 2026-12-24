package ma.urbaneye.ai.domain;

import java.util.Objects;

public record AnalysisResult(IncidentCategory category, Short severity, String recommendedServiceName,
                             String summary, AnalysisStatus status) {
    public AnalysisResult {
        Objects.requireNonNull(status);
        if (severity != null && (severity < 1 || severity > 5)) {
            throw new IllegalArgumentException("Severity outside 1..5");
        }
        if (status == AnalysisStatus.DONE
                && (category == null || category == IncidentCategory.UNKNOWN || severity == null)) {
            throw new IllegalArgumentException("Incomplete classification");
        }
        if (summary == null || summary.isBlank() || summary.length() > 500
                || (recommendedServiceName != null && (recommendedServiceName.isBlank()
                || recommendedServiceName.length() > 100))) {
            throw new IllegalArgumentException("Invalid summary or recommendation");
        }
    }
}
