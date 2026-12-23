package com.proyecto.booking.web;

import com.proyecto.booking.domain.BusinessRuleException;
import com.proyecto.booking.identity.UnauthenticatedException;
import com.proyecto.booking.space.SpaceNotFoundException;
import com.proyecto.booking.space.SpaceUnavailableException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Errores como application/problem+json (RFC 7807). Nunca incluye el valor rechazado. */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(e -> errors.putIfAbsent(e.getField(), messageOf(e)));
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Hay campos inválidos");
        problem.setTitle("Datos inválidos");
        problem.setProperty("errors", errors);
        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    /** Un valor que no se pudo convertir (p. ej. una fecha mal escrita) trae un mensaje técnico en inglés: se reemplaza. */
    private static String messageOf(FieldError error) {
        if (!error.isBindingFailure()) {
            return error.getDefaultMessage();
        }
        TypeMismatchException mismatch = error.unwrap(TypeMismatchException.class);
        if (Instant.class.equals(mismatch.getRequiredType())) {
            return "La fecha no es válida; use ISO-8601 en UTC, por ejemplo 2026-01-16T15:00:00Z";
        }
        return "El valor no tiene el formato esperado";
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "El cuerpo de la petición no es un JSON válido");
        problem.setTitle("Cuerpo inválido");
        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    @ExceptionHandler(UnauthenticatedException.class)
    ProblemDetail unauthenticated(UnauthenticatedException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getMessage());
        problem.setTitle("Sin identidad");
        return problem;
    }

    @ExceptionHandler(SpaceNotFoundException.class)
    ProblemDetail spaceNotFound(SpaceNotFoundException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Espacio no encontrado");
        return problem;
    }

    @ExceptionHandler(SpaceUnavailableException.class)
    ProblemDetail spaceUnavailable(SpaceUnavailableException ex) {
        log.warn("resource-service no disponible: {}", ex.getMessage());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "No se pudo consultar el espacio; intente de nuevo en unos segundos");
        problem.setTitle("Servicio de espacios no disponible");
        return problem;
    }

    @ExceptionHandler(BusinessRuleException.class)
    ProblemDetail businessRule(BusinessRuleException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage());
        problem.setTitle("Regla de negocio incumplida");
        problem.setProperty("rule", ex.getRule());
        return problem;
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception ex) {
        log.error("Error inesperado", ex);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
                "Error interno; inténtelo más tarde");
        problem.setTitle("Error interno");
        return problem;
    }
}
