package ma.urbaneye.incident.incident;

import jakarta.validation.Valid;
import ma.urbaneye.incident.security.IncidentActor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/incidents")
public class IncidentController {
    private final IncidentService service;

    public IncidentController(IncidentService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public IncidentResponse create(@Valid @RequestBody CreateIncidentRequest request,
                                   @AuthenticationPrincipal IncidentActor actor) {
        return IncidentResponse.from(service.create(request, actor));
    }

    @GetMapping
    public PagedModel<IncidentResponse> search(
            @RequestParam(required = false) IncidentStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            @AuthenticationPrincipal IncidentActor actor) {
        return new PagedModel<>(service.search(status, pageable, actor).map(IncidentResponse::from));
    }

    @PatchMapping("/{id}/status")
    public IncidentResponse changeStatus(@PathVariable Long id, @Valid @RequestBody ChangeStatusRequest request,
                                         @AuthenticationPrincipal IncidentActor actor) {
        return IncidentResponse.from(service.changeStatus(id, request.status(), actor));
    }

    @PatchMapping("/{id}/assign")
    public IncidentResponse assign(@PathVariable Long id, @Valid @RequestBody AssignIncidentRequest request,
                                   @AuthenticationPrincipal IncidentActor actor) {
        return IncidentResponse.from(service.assign(id, request.municipalServiceId(), actor));
    }

    @GetMapping("/{id}/history")
    public List<StatusHistoryResponse> history(@PathVariable Long id, @AuthenticationPrincipal IncidentActor actor) {
        return service.findHistory(id, actor).stream().map(StatusHistoryResponse::from).toList();
    }
}
