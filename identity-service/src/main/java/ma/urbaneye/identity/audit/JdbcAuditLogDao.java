package ma.urbaneye.identity.audit;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.ZoneOffset;
import java.util.List;

@Repository
public class JdbcAuditLogDao implements AuditLogDao {

    private final JdbcTemplate jdbcTemplate;

    private final AuditLogRowMapper rowMapper =
            new AuditLogRowMapper();

    public JdbcAuditLogDao(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void save(AuditLog auditLog) {

        String sql = """
            INSERT INTO audit_logs (
                actor_id,
                action,
                target_type,
                target_id,
                details,
                created_at
            )
            VALUES (?, ?, ?, ?, ?, ?)
            """;

        jdbcTemplate.update(
                sql,
                auditLog.actorId(),
                auditLog.action().name(),

                auditLog.targetType() == null
                        ? null
                        : auditLog.targetType().name(),

                auditLog.targetId(),
                auditLog.details(),
                auditLog.createdAt().atOffset(ZoneOffset.UTC)
        );
    }

    @Override
    public List<AuditLog> findByActorId(Long actorId) {

        String sql = """
            SELECT *
            FROM audit_logs
            WHERE actor_id = ?
            ORDER BY created_at DESC, id DESC
            """;

        return jdbcTemplate.query(
                sql,
                rowMapper,
                actorId
        );
    }

    @Override
    public List<AuditLog> findRecent(int limit) {

        if (limit < 1 || limit > 100) {
            throw new IllegalArgumentException(
                    "Limit must be between 1 and 100"
            );
        }

        String sql = """
            SELECT *
            FROM audit_logs
            ORDER BY created_at DESC, id DESC
            LIMIT ?
            """;

        return jdbcTemplate.query(
                sql,
                rowMapper,
                limit
        );
    }
}