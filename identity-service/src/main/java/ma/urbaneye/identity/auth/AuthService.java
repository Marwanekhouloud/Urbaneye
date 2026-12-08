package ma.urbaneye.identity.auth;

import ma.urbaneye.identity.auth.dto.AuthResponse;
import ma.urbaneye.identity.auth.dto.LoginRequest;
import ma.urbaneye.identity.auth.dto.RegisterRequest;
import ma.urbaneye.identity.auth.dto.RefreshRequest;
import ma.urbaneye.identity.auth.dto.LogoutRequest;

import ma.urbaneye.identity.role.RoleName;

import ma.urbaneye.identity.security.CustomUserDetails;
import ma.urbaneye.identity.security.JwtService;

import ma.urbaneye.identity.token.RefreshTokenService;

import ma.urbaneye.identity.user.User;
import ma.urbaneye.identity.user.UserService;
import ma.urbaneye.identity.user.dto.CreateUserRequest;
import ma.urbaneye.identity.user.dto.UserResponse;

import ma.urbaneye.identity.audit.AuditService;
import ma.urbaneye.identity.audit.AuditAction;
import ma.urbaneye.identity.audit.AuditTargetType;

import org.springframework.beans.factory.annotation.Value;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    @Value("${urbaneye.jwt.expiration}")
    private long accessTokenExpiration;

    private final UserService userService;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final AuditService auditService;

    public AuthService(
            UserService userService,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            RefreshTokenService refreshTokenService,
            AuditService auditService
    ) {
        this.userService = userService;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.auditService = auditService;
    }

    // =========================
    // REGISTER
    // =========================

    @Transactional
    public UserResponse register(RegisterRequest request) {

        CreateUserRequest createUserRequest =
                new CreateUserRequest(
                        request.firstName(),
                        request.lastName(),
                        request.email(),
                        request.password(),
                        request.phoneNumber(),
                        RoleName.CITIZEN,
                        request.cityId()
                );

        return userService.registerCitizen(
                createUserRequest
        );
    }

    // =========================
    // LOGIN
    // =========================

    @Transactional
    public AuthResponse login(LoginRequest request) {

        Authentication authentication;

        try {

            authentication =
                    authenticationManager.authenticate(
                            UsernamePasswordAuthenticationToken
                                    .unauthenticated(
                                            request.email(),
                                            request.password()
                                    )
                    );

        } catch (AuthenticationServiceException ex) {

            throw ex;

        } catch (AuthenticationException ex) {

            auditService.logIndependent(
                    null,
                    AuditAction.LOGIN_FAILED,
                    AuditTargetType.USER,
                    null,
                    "Authentication failed"
            );

            throw ex;
        }

        CustomUserDetails userDetails =
                (CustomUserDetails) authentication.getPrincipal();

        String accessToken =
                jwtService.generateAccessToken(userDetails);

        var refreshToken =
                refreshTokenService.generate(
                        userDetails.getId()
                );

        UserResponse user =
                userService.findById(userDetails.getId());

        auditService.log(
                userDetails.getId(),
                AuditAction.LOGIN_SUCCESS,
                AuditTargetType.USER,
                userDetails.getId(),
                "User logged in successfully"
        );

        return new AuthResponse(
                accessToken,
                refreshToken.token(),
                "Bearer",
                accessTokenExpiration,
                user
        );
    }

    // =========================
    // REFRESH TOKEN
    // =========================

    @Transactional
    public AuthResponse refresh(RefreshRequest request) {

        var refreshToken =
                refreshTokenService.rotate(
                        request.refreshToken()
                );

        User user =
                userService.getById(
                        refreshToken.userId()
                );

        CustomUserDetails userDetails =
                new CustomUserDetails(user);

        String accessToken =
                jwtService.generateAccessToken(userDetails);

        UserResponse userResponse =
                userService.findById(userDetails.getId());

        return new AuthResponse(
                accessToken,
                refreshToken.token(),
                "Bearer",
                accessTokenExpiration,
                userResponse
        );
    }

    // =========================
    // LOGOUT
    // =========================

    @Transactional
    public void logout(LogoutRequest request) {

        refreshTokenService.revoke(
                request.refreshToken()
        );
    }
}