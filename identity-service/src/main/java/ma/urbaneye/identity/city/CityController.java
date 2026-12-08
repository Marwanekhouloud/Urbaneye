package ma.urbaneye.identity.city;

import jakarta.validation.Valid;

import ma.urbaneye.identity.city.dto.*;
import ma.urbaneye.identity.security.CurrentUserService;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.access.prepost.PreAuthorize;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/cities")
public class CityController {

    private final CityService cityService;
    private final CurrentUserService currentUserService;

    public CityController(
            CityService cityService,
            CurrentUserService currentUserService
    ) {
        this.cityService = cityService;
        this.currentUserService = currentUserService;
    }

    // =========================
    // PUBLIC ENDPOINT
    // =========================

    @GetMapping("/active")
    public ResponseEntity<List<CityResponse>> findAllEnabled() {

        return ResponseEntity.ok(
                cityService.findAllEnabled()
        );
    }

    // =========================
    // ADMINISTRATION
    // =========================

    @GetMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<Page<CityResponse>> findAll(
            @PageableDefault(size = 20, sort = "id")
            Pageable pageable
    ) {

        return ResponseEntity.ok(
                cityService.findAll(pageable)
        );
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<CityResponse> findById(
            @PathVariable Long id
    ) {

        return ResponseEntity.ok(
                cityService.findById(id)
        );
    }

    @PostMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<CityResponse> create(
            @Valid @RequestBody CreateCityRequest request
    ) {

        CityResponse response = cityService.create(
                request,
                currentUserService.getUserId()
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<CityResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateCityRequest request
    ) {

        return ResponseEntity.ok(
                cityService.update(
                        id,
                        request,
                        currentUserService.getUserId()
                )
        );
    }

    @PatchMapping("/{id}/enable")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<CityResponse> enable(
            @PathVariable Long id
    ) {

        return ResponseEntity.ok(
                cityService.enable(
                        id,
                        currentUserService.getUserId()
                )
        );
    }

    @PatchMapping("/{id}/disable")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<CityResponse> disable(
            @PathVariable Long id
    ) {

        return ResponseEntity.ok(
                cityService.disable(
                        id,
                        currentUserService.getUserId()
                )
        );
    }
}