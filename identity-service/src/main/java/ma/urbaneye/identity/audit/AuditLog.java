package ma.urbaneye.identity.audit;

import java.time.Instant;

public record AuditLog(

        Long id,
        Long actorId,
        AuditAction action,
        AuditTargetType targetType,
        Long targetId,
        String details,
        Instant createdAt

) {
}