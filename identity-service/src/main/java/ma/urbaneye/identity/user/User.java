package ma.urbaneye.identity.user;

import jakarta.persistence.*;
import ma.urbaneye.identity.city.City;
import ma.urbaneye.identity.role.Role;
import ma.urbaneye.identity.role.RoleName;
import ma.urbaneye.identity.common.entity.BaseAuditableEntity;

import java.util.Objects;

@Entity
@Table(name = "users")
public class User extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "first_name",
            nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name",
            nullable = false, length = 100)
    private String lastName;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "password_hash",
            nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "phone_number", length = 30)
    private String phoneNumber;

    @Column(nullable = false)
    private boolean enabled = true;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "role_id", nullable = false)
    private Role role;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "city_id")
    private City city;

    protected User() {
    }

    public User(
            String firstName,
            String lastName,
            String email,
            String passwordHash,
            String phoneNumber,
            Role role,
            City city) {

        validateAssignment(role, city);

        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.passwordHash = passwordHash;
        this.phoneNumber = phoneNumber;
        this.role = role;
        this.city = city;
    }

    public Long getId() {
        return id;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public Role getRole() {
        return role;
    }

    public City getCity() {
        return city;
    }

    public void updateProfile(
            String firstName,
            String lastName,
            String phoneNumber) {

        this.firstName = firstName;
        this.lastName = lastName;
        this.phoneNumber = phoneNumber;
    }

    public void changePasswordHash(String passwordHash) {
        this.passwordHash = Objects.requireNonNull(
                passwordHash
        );
    }

    public void changeAssignment(Role role, City city) {
        validateAssignment(role, city);

        this.role = role;
        this.city = city;
    }

    public void enable() {
        this.enabled = true;
    }

    public void disable() {
        this.enabled = false;
    }

    private static void validateAssignment(
            Role role, City city) {

        Objects.requireNonNull(role, "Role is required");

        RoleName roleName = Objects.requireNonNull(
                role.getName(), "Role name is required"
        );

        switch (roleName) {
            case CITY_ADMIN, AGENT -> {
                if (city == null) {
                    throw new IllegalArgumentException(
                            "A city is required for this role"
                    );
                }
            }

            case SUPER_ADMIN -> {
                if (city != null) {
                    throw new IllegalArgumentException(
                            "Super admin cannot belong to a city"
                    );
                }
            }

            case CITIZEN -> {
                // City is optional
            }
        }
    }
}