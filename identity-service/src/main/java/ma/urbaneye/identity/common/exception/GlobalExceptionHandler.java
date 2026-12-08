package ma.urbaneye.identity.common.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.MethodArgumentNotValidException;

import org.springframework.validation.FieldError;

import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.access.AccessDeniedException;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    // =========================
    // RESOURCE NOT FOUND
    // =========================

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleNotFound(
            ResourceNotFoundException exception) {

        return buildProblem(
                HttpStatus.NOT_FOUND,
                "Resource not found",
                exception.getMessage()
        );
    }

    // =========================
    // CONFLICT
    // =========================

    @ExceptionHandler(ConflictException.class)
    public ProblemDetail handleConflict(
            ConflictException exception) {

        return buildProblem(
                HttpStatus.CONFLICT,
                "Resource conflict",
                exception.getMessage()
        );
    }

    // =========================
    // BUSINESS RULE
    // =========================

    @ExceptionHandler(BusinessRuleException.class)
    public ProblemDetail handleBusinessRule(
            BusinessRuleException exception) {

        return buildProblem(
                HttpStatus.UNPROCESSABLE_ENTITY,
                "Business rule violation",
                exception.getMessage()
        );
    }

    // =========================
    // VALIDATION
    // =========================

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(
            MethodArgumentNotValidException exception) {

        Map<String, String> errors = new LinkedHashMap<>();

        for (FieldError error :
                exception.getBindingResult().getFieldErrors()) {

            errors.putIfAbsent(
                    error.getField(),
                    error.getDefaultMessage()
            );
        }

        ProblemDetail problem = buildProblem(
                HttpStatus.BAD_REQUEST,
                "Validation failed",
                "One or more fields are invalid"
        );

        problem.setProperty("errors", errors);

        return problem;
    }

    // =========================
    // REFRESH TOKEN
    // =========================

    @ExceptionHandler(InvalidRefreshTokenException.class)
    public ProblemDetail handleInvalidRefreshToken(
            InvalidRefreshTokenException exception) {

        return buildProblem(
                HttpStatus.UNAUTHORIZED,
                "Invalid refresh token",
                exception.getMessage()
        );
    }

    // =========================
    // AUTHENTICATION
    // =========================

    @ExceptionHandler(AuthenticationException.class)
    public ProblemDetail handleAuthentication(
            AuthenticationException exception) {

        return buildProblem(
                HttpStatus.UNAUTHORIZED,
                "Authentication failed",
                "Invalid credentials or unavailable account"
        );
    }

    // =========================
    // AUTHENTICATION SERVICE
    // =========================

    @ExceptionHandler(AuthenticationServiceException.class)
    public ProblemDetail handleAuthenticationService(
            AuthenticationServiceException exception) {

        return buildProblem(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Authentication service error",
                "Authentication service unavailable"
        );
    }

    // =========================
    // ACCESS DENIED
    // =========================

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(
            AccessDeniedException exception) {

        return buildProblem(
                HttpStatus.FORBIDDEN,
                "Access denied",
                "You do not have permission to perform this operation"
        );
    }

    // =========================
    // PRIVATE HELPERS
    // =========================

    private ProblemDetail buildProblem(
            HttpStatus status,
            String title,
            String detail) {

        ProblemDetail problem =
                ProblemDetail.forStatusAndDetail(
                        status,
                        detail
                );

        problem.setTitle(title);

        return problem;
    }
}