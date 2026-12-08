package ma.urbaneye.identity.audit;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/audit-logs")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class AuditController {

    private final AuditService auditService;

    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    public ResponseEntity<?> findRecent(
            @RequestParam(defaultValue = "50") int limit
    ) {

        int safeLimit = Math.max(
                1,
                Math.min(limit, 100)
        );

        return ResponseEntity.ok(
                auditService.findRecent(safeLimit)
        );
    }

    @GetMapping("/actor/{actorId}")
    public ResponseEntity<?> findByActorId(
            @PathVariable Long actorId
    ) {

        return ResponseEntity.ok(
                auditService.findByActorId(actorId)
        );
    }
}