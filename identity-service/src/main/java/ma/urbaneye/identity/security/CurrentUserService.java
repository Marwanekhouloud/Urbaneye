package ma.urbaneye.identity.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

@Service
public class CurrentUserService {

    public Authentication getAuthentication() {

        Authentication authentication =
                SecurityContextHolder
                        .getContext()
                        .getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof Jwt)) {

            throw new AccessDeniedException(
                    "Authentication required"
            );
        }

        return authentication;
    }

    public Jwt getJwt() {

        return (Jwt) getAuthentication().getPrincipal();
    }

    public Long getUserId() {

        return Long.valueOf(getJwt().getSubject());
    }

    public Long getCityId() {

        Number cityId = getJwt().getClaim("city_id");

        return cityId == null
                ? null
                : cityId.longValue();
    }

    public boolean hasRole(String role) {

        return getAuthentication()
                .getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority()
                                .equals("ROLE_" + role)
                );
    }

    public boolean isSuperAdmin() {

        return hasRole("SUPER_ADMIN");
    }

    public boolean isCityAdmin() {

        return hasRole("CITY_ADMIN");
    }
}