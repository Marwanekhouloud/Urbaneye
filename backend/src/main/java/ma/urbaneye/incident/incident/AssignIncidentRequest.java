package ma.urbaneye.incident.incident;

import jakarta.validation.constraints.NotNull;

public record AssignIncidentRequest(@NotNull Long municipalServiceId) {
}
