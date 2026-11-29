package ma.urbaneye.incident.municipalservice;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
@Service
public class MunicipalServiceService {
    private final MunicipalServiceRepository repository;
    public MunicipalServiceService(MunicipalServiceRepository repository){
        this.repository = repository;
    }
    @Transactional(readOnly = true)
    public List<MunicipalService>findAll(){
        return repository.findAll();
    }
}
