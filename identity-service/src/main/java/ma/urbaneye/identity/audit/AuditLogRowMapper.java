package ma.urbaneye.identity.audit;

import org.springframework.jdbc.core.RowMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;

public class AuditLogRowMapper
        implements RowMapper<AuditLog> {

    @Override
    public AuditLog mapRow(
            ResultSet rs,
            int rowNum) throws SQLException {

        String targetType =
                rs.getString("target_type");

        return new AuditLog(

                rs.getLong("id"),

                rs.getObject("actor_id", Long.class),

                AuditAction.valueOf(
                        rs.getString("action")
                ),

                targetType == null
                        ? null
                        : AuditTargetType.valueOf(targetType),

                rs.getObject("target_id", Long.class),

                rs.getString("details"),

                rs.getObject(
                        "created_at",
                        OffsetDateTime.class
                ).toInstant()
        );
    }
}