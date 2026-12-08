package ma.urbaneye.identity.auth;

import jakarta.validation.Valid;

import ma.urbaneye.identity.auth.dto.AuthResponse;
import ma.urbaneye.identity.auth.dto.LoginRequest;
import ma.urbaneye.identity.auth.dto.RegisterRequest;
import ma.urbaneye.identity.auth.dto.RefreshRequest;
import ma.urbaneye.identity.auth.dto.LogoutRequest;

import ma.urbaneye.identity.user.dto.UserResponse;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(
            @Valid @RequestBody RegisterRequest request
    ) {

        UserResponse response =
                authService.register(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request
    ) {

        return ResponseEntity
                .ok(authService.login(request));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(
            @Valid @RequestBody RefreshRequest request
    ) {

        return ResponseEntity
                .ok(authService.refresh(request));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @Valid @RequestBody LogoutRequest request
    ) {

        authService.logout(request);

        return ResponseEntity
                .noContent()
                .build();
    }
}