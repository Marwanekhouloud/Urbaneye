package ma.urbaneye.incident.incident;

import java.time.Instant;

public record StatusHistoryResponse(
        Long id, Long changedBy, IncidentStatus oldStatus, IncidentStatus newStatus, Instant changedAt
){
    public static StatusHistoryResponse from (StatusHistory i){
        return new StatusHistoryResponse(
            i.getId(), i.getChangedBy(), i.getOldStatus(), i.getNewStatus(), i.getChangedAt()
        );
    }
}
