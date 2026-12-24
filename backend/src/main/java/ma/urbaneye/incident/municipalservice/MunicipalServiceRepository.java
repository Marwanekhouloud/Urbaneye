package ma.urbaneye.incident.municipalservice;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MunicipalServiceRepository extends JpaRepository<MunicipalService, Long> {
    long countByName(String name);
}
