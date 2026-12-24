package ma.urbaneye.incident.incident;

import ma.urbaneye.incident.municipalservice.MunicipalServiceNotFoundException;
import ma.urbaneye.incident.municipalservice.MunicipalServiceRepository;
import ma.urbaneye.incident.security.IncidentActor;
import ma.urbaneye.incident.messaging.IncidentOutbox;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class IncidentService {
    private final IncidentRepository repository;
    private final StatusHistoryRepository historyRepository;
    private final MunicipalServiceRepository municipalServiceRepository;
    private final IncidentOutbox outbox;

    public IncidentService(IncidentRepository repository, StatusHistoryRepository historyRepository,
                           MunicipalServiceRepository municipalServiceRepository, IncidentOutbox outbox) {
        this.repository = repository;
        this.historyRepository = historyRepository;
        this.municipalServiceRepository = municipalServiceRepository;
        this.outbox = outbox;
    }

    @Transactional
    @PreAuthorize("hasRole('CITIZEN')")
    public Incident create(CreateIncidentRequest request, IncidentActor actor) {
        Incident incident = repository.save(new Incident(
                request.title(), request.description(), request.latitude(), request.longitude(),
                request.address(), actor.userId(), actor.cityId()
        ));
        historyRepository.save(new StatusHistory(incident, null, IncidentStatus.REPORTED, actor.userId()));
        outbox.enqueue(incident);
        return incident;
    }

    public Page<Incident> search(IncidentStatus status, Pageable pageable, IncidentActor actor) {
        Specification<Incident> filter = visibleTo(actor);
        if (status != null) {
            filter = filter.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        return repository.findAll(filter, pageable);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('AGENT', 'CITY_ADMIN', 'SUPER_ADMIN')")
    public Incident changeStatus(Long id, IncidentStatus newStatus, IncidentActor actor) {
        Incident incident = findVisible(id, actor);
        IncidentStatus old = incident.getStatus();
        incident.changeStatus(newStatus);
        historyRepository.save(new StatusHistory(incident, old, newStatus, actor.userId()));
        return incident;
    }

    @Transactional
    @PreAuthorize("hasAnyRole('CITY_ADMIN', 'SUPER_ADMIN')")
    public Incident assign(Long id, Long municipalServiceId, IncidentActor actor) {
        Incident incident = findVisible(id, actor);
        var service = municipalServiceRepository.findById(municipalServiceId)
                .orElseThrow(() -> new MunicipalServiceNotFoundException(municipalServiceId));
        IncidentStatus old = incident.getStatus();
        incident.assignedTo(service);
        historyRepository.save(new StatusHistory(incident, old, IncidentStatus.ASSIGNED, actor.userId()));
        return incident;
    }

    public List<StatusHistory> findHistory(Long id, IncidentActor actor) {
        findVisible(id, actor);
        return historyRepository.findByIncidentIdOrderByChangedAtDesc(id);
    }

    private Incident findVisible(Long id, IncidentActor actor) {
        return repository.findOne(visibleTo(actor).and((root, query, cb) -> cb.equal(root.get("id"), id)))
                .orElseThrow(() -> new IncidentNotFoundException(id));
    }

    private Specification<Incident> visibleTo(IncidentActor actor) {
        return switch (actor.role()) {
            case CITIZEN -> (root, query, cb) -> cb.and(
                    cb.isTrue(root.get("authorVerified")), cb.equal(root.get("authorId"), actor.userId()));
            case AGENT, CITY_ADMIN -> (root, query, cb) -> cb.equal(root.get("cityId"), actor.cityId());
            case SUPER_ADMIN -> Specification.unrestricted();
        };
    }
}
