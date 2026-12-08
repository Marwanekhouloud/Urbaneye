package ma.urbaneye.identity.user;

import jakarta.validation.Valid;

import ma.urbaneye.identity.role.RoleName;
import ma.urbaneye.identity.security.CurrentUserService;
import ma.urbaneye.identity.user.dto.*;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.access.prepost.PreAuthorize;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;
    private final CurrentUserService currentUserService;

    public UserController(
            UserService userService,
            CurrentUserService currentUserService
    ) {
        this.userService = userService;
        this.currentUserService = currentUserService;
    }

    // =========================
    // CURRENT USER
    // =========================

    @GetMapping("/me")
    public ResponseEntity<UserResponse> me() {

        return ResponseEntity.ok(
                userService.findCurrentUser()
        );
    }

    @PatchMapping("/me")
    public ResponseEntity<UserResponse> updateMe(
            @Valid @RequestBody UpdateProfileRequest request
    ) {

        Long userId = currentUserService.getUserId();

        return ResponseEntity.ok(
                userService.updateProfile(
                        userId,
                        request,
                        userId
                )
        );
    }

    @PutMapping("/me/password")
    public ResponseEntity<Void> changePassword(
            @Valid @RequestBody ChangePasswordRequest request
    ) {

        userService.changePassword(
                currentUserService.getUserId(),
                request
        );

        return ResponseEntity.noContent().build();
    }

    // =========================
    // USER ADMINISTRATION
    // =========================

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'CITY_ADMIN')")
    public ResponseEntity<Page<UserResponse>> findAll(

            @RequestParam(required = false)
            Long cityId,

            @RequestParam(required = false)
            RoleName role,

            @PageableDefault(size = 20, sort = "id")
            Pageable pageable
    ) {

        return ResponseEntity.ok(
                userService.findManagedUsers(
                        cityId,
                        role,
                        pageable
                )
        );
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'CITY_ADMIN')")
    public ResponseEntity<UserResponse> findById(
            @PathVariable Long id
    ) {

        return ResponseEntity.ok(
                userService.findManagedUser(id)
        );
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'CITY_ADMIN')")
    public ResponseEntity<UserResponse> create(
            @Valid @RequestBody CreateUserRequest request
    ) {

        UserResponse response = userService.create(
                request,
                currentUserService.getUserId()
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @PatchMapping("/{id}/profile")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'CITY_ADMIN')")
    public ResponseEntity<UserResponse> updateProfile(
            @PathVariable Long id,
            @Valid @RequestBody UpdateProfileRequest request
    ) {

        return ResponseEntity.ok(
                userService.updateManagedProfile(id, request)
        );
    }

    // =========================
    // ROLE AND CITY ASSIGNMENT
    // =========================

    @PatchMapping("/{id}/assignment")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<UserResponse> changeAssignment(
            @PathVariable Long id,
            @Valid @RequestBody ChangeAssignmentRequest request
    ) {

        return ResponseEntity.ok(
                userService.changeAssignment(
                        id,
                        request,
                        currentUserService.getUserId()
                )
        );
    }

    // =========================
    // ACCOUNT STATUS
    // =========================

    @PatchMapping("/{id}/enable")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'CITY_ADMIN')")
    public ResponseEntity<UserResponse> enable(
            @PathVariable Long id
    ) {

        return ResponseEntity.ok(
                userService.enable(
                        id,
                        currentUserService.getUserId()
                )
        );
    }

    @PatchMapping("/{id}/disable")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'CITY_ADMIN')")
    public ResponseEntity<UserResponse> disable(
            @PathVariable Long id
    ) {

        return ResponseEntity.ok(
                userService.disable(
                        id,
                        currentUserService.getUserId()
                )
        );
    }
}