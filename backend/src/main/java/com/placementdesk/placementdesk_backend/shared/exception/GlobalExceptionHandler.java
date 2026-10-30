package com.placementdesk.placementdesk_backend.shared.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(org.springframework.web.bind.MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidationException(
        org.springframework.web.bind.MethodArgumentNotValidException exception,
        HttpServletRequest request) {

        String message = exception.getBindingResult().getFieldErrors().stream()
            .map(error -> error.getField() + ": " + error.getDefaultMessage())
            .reduce((a, b) -> a + "; " + b)
            .orElse("Validation failed");

        return buildResponse(
            HttpStatus.BAD_REQUEST,
            message,
            request
        );
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(
        IllegalArgumentException exception,
        HttpServletRequest request) {

        return buildResponse(
            HttpStatus.BAD_REQUEST,
            exception.getMessage(),
            request
        );
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, Object>> handleConflict(
        IllegalStateException exception,
        HttpServletRequest request) {

        return buildResponse(
            HttpStatus.CONFLICT,
            exception.getMessage(),
            request
        );
    }

    @ExceptionHandler(com.placementdesk.placementdesk_backend.scheduling.exception.SchedulingConflictException.class)
    public ResponseEntity<Map<String, Object>> handleSchedulingConflict(
        com.placementdesk.placementdesk_backend.scheduling.exception.SchedulingConflictException exception,
        HttpServletRequest request) {

        Map<String, Object> body = Map.of(
            "timestamp", Instant.now().toString(),
            "status", HttpStatus.CONFLICT.value(),
            "error", HttpStatus.CONFLICT.getReasonPhrase(),
            "conflictType", exception.getConflictType(),
            "message", exception.getMessage(),
            "path", request.getRequestURI()
        );

        return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
    }

    @ExceptionHandler(org.springframework.dao.PessimisticLockingFailureException.class)
    public ResponseEntity<Map<String, Object>> handlePessimisticLockFailure(
        Exception exception,
        HttpServletRequest request) {

        return buildResponse(
            HttpStatus.CONFLICT,
            "Resource is currently being scheduled by another concurrent request. Please retry.",
            request
        );
    }

    @ExceptionHandler({
        org.springframework.orm.ObjectOptimisticLockingFailureException.class,
        jakarta.persistence.OptimisticLockException.class
    })
    public ResponseEntity<Map<String, Object>> handleOptimisticLockConflict(
        Exception exception,
        HttpServletRequest request) {

        return buildResponse(
            HttpStatus.CONFLICT,
            "Concurrent modification detected. The record was updated by another transaction.",
            request
        );
    }

    @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> handleDataIntegrityViolation(
        org.springframework.dao.DataIntegrityViolationException exception,
        HttpServletRequest request) {

        String message = exception.getMessage() != null ? exception.getMessage() : "";
        if (message.toLowerCase().contains("uq_drive_application_student") || message.toLowerCase().contains("duplicate")) {
            return buildResponse(
                HttpStatus.CONFLICT,
                "You have already applied to this drive",
                request
            );
        }

        return buildResponse(
            HttpStatus.CONFLICT,
            "A conflicting database record already exists.",
            request
        );
    }

    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> handleAccessDenied(
        org.springframework.security.access.AccessDeniedException exception,
        HttpServletRequest request) {

        return buildResponse(
            HttpStatus.FORBIDDEN,
            exception.getMessage(),
            request
        );
    }

    private ResponseEntity<Map<String, Object>> buildResponse(
        HttpStatus status,
        String message,
        HttpServletRequest request) {

        Map<String, Object> body = Map.of(
            "timestamp", Instant.now().toString(),
            "status", status.value(),
            "error", status.getReasonPhrase(),
            "message", message,
            "path", request.getRequestURI()
        );

        return ResponseEntity.status(status).body(body);
    }
}
