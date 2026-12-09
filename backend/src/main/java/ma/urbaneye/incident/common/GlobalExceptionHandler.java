package ma.urbaneye.incident.common;

import ma.urbaneye.incident.incident.IncidentNotFoundException;
import ma.urbaneye.incident.incident.InvalidStatusTransitionException;
import org.springframework.dao.OptimisticLockingFailureException;
import ma.urbaneye.incident.municipalservice.MunicipalServiceNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Map;
@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(OptimisticLockingFailureException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Map<String, String> concurrentUpdate() {
        return Map.of("error", "Cet incident a été modifié. Rechargez-le avant de réessayer.");
    }

    @ExceptionHandler(IncidentNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, String> notFound(IncidentNotFoundException e){
        return Map.of("error", e.getMessage());
    }
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> invalid(MethodArgumentNotValidException e){
        Map<String, String> errors = new HashMap<>();
        e.getBindingResult().getFieldErrors().forEach(f->errors.put(f.getField(), f.getDefaultMessage()));
        return errors;
    }
    @ExceptionHandler(InvalidStatusTransitionException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Map<String, String> invalidTransition(InvalidStatusTransitionException e){
        return Map.of("error", e.getMessage());
    }
    @ExceptionHandler(MunicipalServiceNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, String> serviceNotFound(MunicipalServiceNotFoundException e){
        return Map.of("error", e.getMessage());
    }
}
