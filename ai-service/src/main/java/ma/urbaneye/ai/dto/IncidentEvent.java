package ma.urbaneye.ai.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record IncidentEvent(
        @JsonProperty("incidentId") Long id,  // Mappe incidentId → id
        String description,
        String category
) {}