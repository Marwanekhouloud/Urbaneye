package ma.urbaneye.incident.incident;

import ma.urbaneye.incident.municipalservice.MunicipalService;
import ma.urbaneye.incident.municipalservice.MunicipalServiceNotFoundException;
import ma.urbaneye.incident.municipalservice.MunicipalServiceRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class IncidentService {
    private final IncidentRepository repository;
    private final StatusHistoryRepository historyRepository;
    private final MunicipalServiceRepository municipalServiceRepository;
    public IncidentService(IncidentRepository repository, StatusHistoryRepository historyRepository, MunicipalServiceRepository municipalServiceRepository){
        this.repository = repository;
        this.historyRepository = historyRepository;
        this.municipalServiceRepository = municipalServiceRepository;
    }
    @Transactional
    public Incident create(CreateIncidentRequest r, long authorId){
        Incident saved = repository.save(new Incident(
                r.title(),r.description(),r.latitude(),r.longitude(),r.address(),authorId
        ));
        historyRepository.save(new StatusHistory(saved, null, IncidentStatus.REPORTED, authorId));
                return saved;

    }
    @Transactional(readOnly = true)
    public Page<Incident> search(IncidentStatus status, Pageable pageable){
        if(status == null){
            return repository.findAll(pageable);
        }
        return repository.findByStatus(status, pageable);
    }
    @Transactional(readOnly = true)
    public Incident findById(Long id){
        return repository.findById(id).orElseThrow(()-> new IncidentNotFoundException(id));
}
    @Transactional
    public Incident changeStatus(Long id, IncidentStatus newStatus, Long userId){
        Incident incident = findById(id);
        IncidentStatus old = incident.getStatus();
        if(!old.canMoveTo(newStatus)){
            throw new InvalidStatusTransitionException(old, newStatus);
        }
        incident.changeStatus(newStatus);
        historyRepository.save(new StatusHistory(incident, old, newStatus, userId));
        return incident;
    }

    @Transactional
    public Incident assign(Long id, Long municipalServiceId, Long userId){
        Incident incident = findById(id);
        MunicipalService service = municipalServiceRepository.findById(municipalServiceId)
                .orElseThrow(()->new MunicipalServiceNotFoundException(municipalServiceId));
        IncidentStatus old = incident.getStatus();
        if(!old.canMoveTo(IncidentStatus.ASSIGNED)){
            throw new InvalidStatusTransitionException(old, IncidentStatus.ASSIGNED);
        }
        incident.assignedTo(service);
        historyRepository.save(
                new StatusHistory(incident, old, IncidentStatus.ASSIGNED, userId)
        );
        return incident;
    }

    public List<StatusHistory> findHistory(Long incidentId){
        findById(incidentId);
        return historyRepository.findByIncidentIdOrderByChangedAtDesc(incidentId);
    }

}
