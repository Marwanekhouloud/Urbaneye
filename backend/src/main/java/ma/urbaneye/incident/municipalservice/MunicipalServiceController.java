package ma.urbaneye.incident.municipalservice;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

@RestController
@RequestMapping("/api/municipal-services")
public class MunicipalServiceController {
    private final MunicipalServiceService service;
    public MunicipalServiceController(MunicipalServiceService service){
        this.service = service;
    }
    @GetMapping
    public List<MunicipalServiceResponse> findAll(){
        return service.findAll().stream().map(MunicipalServiceResponse::from).toList();
    }

}
