package ma.urbaneye.identity.security;

import ma.urbaneye.identity.role.RoleName;
import ma.urbaneye.identity.user.User;

import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.Serial;
import java.util.Collection;
import java.util.List;

public final class CustomUserDetails
        implements UserDetails, CredentialsContainer {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Long id;

    private final String email;

    private String passwordHash;

    private final RoleName role;

    private final Long cityId;

    private final boolean enabled;

    private final boolean cityEnabled;

    public CustomUserDetails(User user) {

        this.id = user.getId();

        this.email = user.getEmail();

        this.passwordHash = user.getPasswordHash();

        this.role = user.getRole().getName();

        this.cityId = user.getCity() == null
                ? null
                : user.getCity().getId();

        this.enabled = user.isEnabled();

        this.cityEnabled = user.getCity() != null
                && user.getCity().isEnabled();
    }

    public Long getId() {
        return id;
    }

    public RoleName getRole() {
        return role;
    }

    public Long getCityId() {
        return cityId;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public Collection<? extends GrantedAuthority>
    getAuthorities() {

        return List.of(
                new SimpleGrantedAuthority(
                        "ROLE_" + role.name()
                )
        );
    }

    @Override
    public boolean isEnabled() {

        if (!enabled) {
            return false;
        }

        if (role == RoleName.AGENT
                || role == RoleName.CITY_ADMIN) {

            return cityId != null && cityEnabled;
        }

        return true;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public void eraseCredentials() {
        this.passwordHash = null;
    }

    @Override
    public String toString() {
        return "CustomUserDetails{id=" + id + "}";
    }
}