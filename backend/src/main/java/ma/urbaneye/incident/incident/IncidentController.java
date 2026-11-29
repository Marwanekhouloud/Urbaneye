package ma.urbaneye.incident.incident;

import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import java.util.List;
@RestController
@RequestMapping("api/incidents")
public class IncidentController {
    private final IncidentService service;
    public IncidentController(IncidentService service){
        this.service = service;
    }
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public IncidentResponse create(@Valid @RequestBody CreateIncidentRequest request, @RequestHeader("X-User-Id")Long authorId){
        return IncidentResponse.from(service.create(request, authorId));
    }
    @GetMapping
    public PagedModel<IncidentResponse> search(@RequestParam(required = false) IncidentStatus status, @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable){
        return new PagedModel<>(service.search(status, pageable).map(IncidentResponse::from));
    }
    @PatchMapping("/{id}/status")
    public IncidentResponse changeStatus(@PathVariable Long id, @Valid @RequestBody ChangeStatusRequest request, @RequestHeader("X-User-Id") Long userId){
        return IncidentResponse.from(service.changeStatus(id, request.status(), userId));
    }
    @PatchMapping("/{id}/assign")
    public IncidentResponse assign(@PathVariable Long id, @Valid @RequestBody AssignIncidentRequest request,@RequestHeader("X-User-Id")Long userId){
        return IncidentResponse.from(
                service.assign(id, request.municipalServiceId(), userId)
        );
    }
    @GetMapping("/{id}/history")
    public List<StatusHistoryResponse>history(@PathVariable Long id){
        return service.findHistory(id).stream().map(StatusHistoryResponse::from).toList();
    }
}
