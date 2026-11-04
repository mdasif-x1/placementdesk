package com.placementdesk.placementdesk_backend.shared.exception;

import com.placementdesk.placementdesk_backend.studentResume.exception.ResumeUploadException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.Map;
import java.util.NoSuchElementException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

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

    @ExceptionHandler(ResumeUploadException.class)
    public ResponseEntity<Map<String, Object>> handleResumeUploadException(
        ResumeUploadException exception,
        HttpServletRequest request) {

        log.error("Resume upload error at {}: {}", request.getRequestURI(), exception.getMessage(), exception);
        return buildResponse(
            HttpStatus.INTERNAL_SERVER_ERROR,
            exception.getMessage(),
            request
        );
    }

    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, Object>> handleMaxUploadSizeExceeded(
        org.springframework.web.multipart.MaxUploadSizeExceededException exception,
        HttpServletRequest request) {

        return buildResponse(
            HttpStatus.PAYLOAD_TOO_LARGE,
            "Your resume exceeds the maximum allowed file size.",
            request
        );
    }

    @ExceptionHandler(org.springframework.web.HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<Map<String, Object>> handleHttpMediaTypeNotSupported(
        org.springframework.web.HttpMediaTypeNotSupportedException exception,
        HttpServletRequest request) {

        return buildResponse(
            HttpStatus.UNSUPPORTED_MEDIA_TYPE,
            "This file format is not supported. Please upload a PDF file.",
            request
        );
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<Map<String, Object>> handleNoSuchElement(
        NoSuchElementException exception,
        HttpServletRequest request) {

        String message = (exception.getMessage() != null && !exception.getMessage().isBlank())
            ? exception.getMessage()
            : "The requested information could not be found.";

        return buildResponse(
            HttpStatus.NOT_FOUND,
            message,
            request
        );
    }

    @ExceptionHandler(org.springframework.security.core.AuthenticationException.class)
    public ResponseEntity<Map<String, Object>> handleAuthenticationException(
        org.springframework.security.core.AuthenticationException exception,
        HttpServletRequest request) {

        return buildResponse(
            HttpStatus.UNAUTHORIZED,
            "Your session has expired. Please log in again.",
            request
        );
    }

    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> handleAccessDenied(
        org.springframework.security.access.AccessDeniedException exception,
        HttpServletRequest request) {

        String msg = exception.getMessage();
        String message = (msg != null && !msg.isBlank() && !msg.equalsIgnoreCase("Access Denied") && !msg.equalsIgnoreCase("Access is denied"))
            ? msg
            : "You don't have permission to perform this action.";

        return buildResponse(
            HttpStatus.FORBIDDEN,
            message,
            request
        );
    }

    @ExceptionHandler(org.springframework.web.client.RestClientException.class)
    public ResponseEntity<Map<String, Object>> handleRestClientException(
        org.springframework.web.client.RestClientException exception,
        HttpServletRequest request) {

        log.error("External client call failed at {}: {}", request.getRequestURI(), exception.getMessage(), exception);
        return buildResponse(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "We couldn't upload your resume right now. Please try again.",
            request
        );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGenericException(
        Exception exception,
        HttpServletRequest request) {

        log.error("Unhandled server exception at {}: {}", request.getRequestURI(), exception.getMessage(), exception);
        return buildResponse(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "Something went wrong on our side. Please try again later.",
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
