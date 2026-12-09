package ma.urbaneye.incident.incident;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface StatusHistoryRepository extends JpaRepository<StatusHistory, Long> {
    List<StatusHistory> findByIncidentIdOrderByChangedAtDesc(Long incidentId);
}
