package ma.urbaneye.identity.audit;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class AuditService {

    private final AuditLogDao auditLogDao;

    public AuditService(AuditLogDao auditLogDao) {
        this.auditLogDao = auditLogDao;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void log(
            Long actorId,
            AuditAction action,
            AuditTargetType targetType,
            Long targetId,
            String details) {

        saveAudit(
                actorId,
                action,
                targetType,
                targetId,
                details
        );
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void logIndependent(
            Long actorId,
            AuditAction action,
            AuditTargetType targetType,
            Long targetId,
            String details) {

        saveAudit(
                actorId,
                action,
                targetType,
                targetId,
                details
        );
    }

    @Transactional(readOnly = true)
    public List<AuditLog> findRecent(int limit) {
        return auditLogDao.findRecent(limit);
    }

    @Transactional(readOnly = true)
    public List<AuditLog> findByActorId(Long actorId) {
        return auditLogDao.findByActorId(actorId);
    }

    private void saveAudit(
            Long actorId,
            AuditAction action,
            AuditTargetType targetType,
            Long targetId,
            String details) {

        AuditLog auditLog = new AuditLog(
                null,
                actorId,
                action,
                targetType,
                targetId,
                details,
                Instant.now()
        );

        auditLogDao.save(auditLog);
    }
}