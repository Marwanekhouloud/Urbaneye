package ma.urbaneye.incident.security;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

import java.util.List;

public record IncidentActor(long userId, Role role, Long cityId) {
    public enum Role { CITIZEN, AGENT, CITY_ADMIN, SUPER_ADMIN }

    static IncidentActor from(Jwt jwt) {
        // Identity émet un rôle unique et une ville facultative pour les citoyens.
        if (!(jwt.getClaims().get("roles") instanceof List<?> roles)
                || roles.size() != 1 || !(roles.getFirst() instanceof String name)) {
            throw new InvalidBearerTokenException("Invalid roles");
        }
        try {
            Role role = Role.valueOf(name);
            long userId = Long.parseLong(jwt.getSubject());
            Object city = jwt.getClaims().get("city_id");
            Long cityId = city == null ? null : Long.valueOf(city.toString());
            if (userId <= 0 || (cityId != null && cityId <= 0)
                    || (cityId == null && (role == Role.AGENT || role == Role.CITY_ADMIN))) {
                throw new InvalidBearerTokenException("Invalid user or city");
            }
            return new IncidentActor(userId, role, cityId);
        } catch (IllegalArgumentException ex) {
            throw new InvalidBearerTokenException("Invalid identity claims");
        }
    }
}
