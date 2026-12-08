package ma.urbaneye.identity.audit;

import java.util.List;

public interface AuditLogDao {

    void save(AuditLog auditLog);

    List<AuditLog> findByActorId(Long actorId);

    List<AuditLog> findRecent(int limit);
}