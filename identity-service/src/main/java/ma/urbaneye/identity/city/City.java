package ma.urbaneye.identity.city;

import jakarta.persistence.*;
import ma.urbaneye.identity.common.entity.BaseAuditableEntity;

@Entity
@Table(name = "cities")
public class City extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, unique = true, length = 50)
    private String code;

    @Column(nullable = false, length = 100)
    private String region;

    @Column(nullable = false)
    private boolean enabled = true;

    protected City() {
    }

    public City(String name, String code, String region) {
        this.name = name;
        this.code = code;
        this.region = region;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getCode() {
        return code;
    }

    public String getRegion() {
        return region;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void updateDetails(String name, String region) {
        this.name = name;
        this.region = region;
    }

    public void enable() {
        this.enabled = true;
    }

    public void disable() {
        this.enabled = false;
    }
}