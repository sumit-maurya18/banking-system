package com.banking.bankingSystem.exceptions;

import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.web.server.ResponseStatusException;

import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger =
            LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // --------------------------------------------------
    // COMMON ERROR RESPONSE
    // --------------------------------------------------

    private ResponseEntity<Map<String, Object>> buildResponse(
            HttpStatus status,
            String message,
            HttpServletRequest request
    ) {
        Map<String, Object> response = new LinkedHashMap<>();

        response.put("timestamp", Instant.now());
        response.put("status", status.value());
        response.put("error", status.getReasonPhrase());
        response.put("message", message);
        response.put("path", request.getRequestURI());

        return ResponseEntity.status(status).body(response);
    }

    // --------------------------------------------------
    // MDC CONTEXT MANAGEMENT
    // --------------------------------------------------

    private void restoreMdcValue(String key, String previousValue) {
        if (previousValue == null) {
            MDC.remove(key);
        } else {
            MDC.put(key, previousValue);
        }
    }

    // --------------------------------------------------
    // COMMON EXPECTED-EXCEPTION LOGGING
    // --------------------------------------------------

    private void logClientException(
            String category,
            HttpStatus status,
            HttpServletRequest request,
            Exception ex
    ) {
        String previousCategory = MDC.get("errorCategory");
        String previousOutcome = MDC.get("outcome");

        try {
            MDC.put("errorCategory", category);
            MDC.put("outcome", "REJECTED");

            logger.warn(
                    "Request failed | category={} | status={} | method={} | path={} | exceptionType={}",
                    category,
                    status.value(),
                    request.getMethod(),
                    request.getRequestURI(),
                    ex.getClass().getSimpleName()
            );

        } finally {
            restoreMdcValue("errorCategory", previousCategory);
            restoreMdcValue("outcome", previousOutcome);
        }
    }

    // --------------------------------------------------
    // ACCOUNT NOT FOUND
    // --------------------------------------------------

    @ExceptionHandler(AccountNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleAccountNotFound(
            AccountNotFoundException ex,
            HttpServletRequest request
    ) {
        logClientException(
                "ACCOUNT_NOT_FOUND",
                HttpStatus.NOT_FOUND,
                request,
                ex
        );

        return buildResponse(
                HttpStatus.NOT_FOUND,
                ex.getMessage(),
                request
        );
    }

    // --------------------------------------------------
    // TRANSACTION NOT FOUND
    // --------------------------------------------------

    @ExceptionHandler(TransactionNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleTransactionNotFound(
            TransactionNotFoundException ex,
            HttpServletRequest request
    ) {
        logClientException(
                "TRANSACTION_NOT_FOUND",
                HttpStatus.NOT_FOUND,
                request,
                ex
        );

        return buildResponse(
                HttpStatus.NOT_FOUND,
                ex.getMessage(),
                request
        );
    }

    // --------------------------------------------------
    // ACCOUNT NOT ACTIVE
    // --------------------------------------------------

    @ExceptionHandler(AccountNotActiveException.class)
    public ResponseEntity<Map<String, Object>> handleAccountNotActive(
            AccountNotActiveException ex,
            HttpServletRequest request
    ) {
        logClientException(
                "ACCOUNT_NOT_ACTIVE",
                HttpStatus.CONFLICT,
                request,
                ex
        );

        return buildResponse(
                HttpStatus.CONFLICT,
                ex.getMessage(),
                request
        );
    }

    // --------------------------------------------------
    // ACCOUNT OWNERSHIP VIOLATION
    // --------------------------------------------------

    @ExceptionHandler(AccountOwnershipException.class)
    public ResponseEntity<Map<String, Object>> handleAccountOwnership(
            AccountOwnershipException ex,
            HttpServletRequest request
    ) {
        logClientException(
                "ACCOUNT_OWNERSHIP_VIOLATION",
                HttpStatus.FORBIDDEN,
                request,
                ex
        );

        return buildResponse(
                HttpStatus.FORBIDDEN,
                ex.getMessage(),
                request
        );
    }

    // --------------------------------------------------
    // INVALID TRANSACTION AMOUNT
    // --------------------------------------------------

    @ExceptionHandler(InvalidTransactionAmountException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidAmount(
            InvalidTransactionAmountException ex,
            HttpServletRequest request
    ) {
        logClientException(
                "INVALID_TRANSACTION_AMOUNT",
                HttpStatus.BAD_REQUEST,
                request,
                ex
        );

        return buildResponse(
                HttpStatus.BAD_REQUEST,
                ex.getMessage(),
                request
        );
    }

    // --------------------------------------------------
    // OPTIMISTIC LOCKING CONFLICT
    // --------------------------------------------------

    @ExceptionHandler({
            OptimisticLockingFailureException.class,
            OptimisticLockException.class
    })
    public ResponseEntity<Map<String, Object>> handleOptimisticLocking(
            Exception ex,
            HttpServletRequest request
    ) {
        logClientException(
                "OPTIMISTIC_LOCK_CONFLICT",
                HttpStatus.CONFLICT,
                request,
                ex
        );

        return buildResponse(
                HttpStatus.CONFLICT,
                "The account was modified by another transaction. "
                        + "Please retry the operation.",
                request
        );
    }

    // --------------------------------------------------
    // DATABASE CONSTRAINT VIOLATION
    // --------------------------------------------------

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> handleDataIntegrityViolation(
            DataIntegrityViolationException ex,
            HttpServletRequest request
    ) {
        logClientException(
                "DATABASE_CONSTRAINT_VIOLATION",
                HttpStatus.CONFLICT,
                request,
                ex
        );

        return buildResponse(
                HttpStatus.CONFLICT,
                "The operation violates a database constraint.",
                request
        );
    }

    // --------------------------------------------------
    // REQUEST VALIDATION FAILURE
    // --------------------------------------------------

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidationFailure(
            MethodArgumentNotValidException ex,
            HttpServletRequest request
    ) {
        String errors = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error ->
                        error.getField() + ": " + error.getDefaultMessage()
                )
                .collect(Collectors.joining("; "));

        logClientException(
                "REQUEST_VALIDATION_FAILURE",
                HttpStatus.BAD_REQUEST,
                request,
                ex
        );

        return buildResponse(
                HttpStatus.BAD_REQUEST,
                errors,
                request
        );
    }

    // --------------------------------------------------
    // IDEMPOTENCY KEY REUSE CONFLICT
    // --------------------------------------------------

    @ExceptionHandler(IdempotencyKeyReuseException.class)
    public ResponseEntity<Map<String, Object>> handleIdempotencyKeyReuse(
            IdempotencyKeyReuseException ex,
            HttpServletRequest request
    ) {
        logClientException(
                "IDEMPOTENCY_KEY_REUSE",
                HttpStatus.CONFLICT,
                request,
                ex
        );

        return buildResponse(
                HttpStatus.CONFLICT,
                ex.getMessage(),
                request
        );
    }

    // --------------------------------------------------
    // HTTP RESPONSE STATUS EXCEPTION
    // --------------------------------------------------

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> handleResponseStatusException(
            ResponseStatusException ex,
            HttpServletRequest request
    ) {
        HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());

        String previousCategory = MDC.get("errorCategory");
        String previousOutcome = MDC.get("outcome");

        try {
            MDC.put("errorCategory", "HTTP_REQUEST_REJECTED");
            MDC.put("outcome", "REJECTED");

            logger.warn(
                    "HTTP request rejected | status={} | method={} | path={} | exceptionType={}",
                    ex.getStatusCode().value(),
                    request.getMethod(),
                    request.getRequestURI(),
                    ex.getClass().getSimpleName()
            );

        } finally {
            restoreMdcValue("errorCategory", previousCategory);
            restoreMdcValue("outcome", previousOutcome);
        }

        if (status == null) {
            Map<String, Object> response = new LinkedHashMap<>();

            response.put("timestamp", Instant.now());
            response.put("status", ex.getStatusCode().value());
            response.put("error", "HTTP Error");
            response.put("message", ex.getReason());
            response.put("path", request.getRequestURI());

            return ResponseEntity.status(ex.getStatusCode()).body(response);
        }

        return buildResponse(
                status,
                ex.getReason() != null
                        ? ex.getReason()
                        : status.getReasonPhrase(),
                request
        );
    }

    // --------------------------------------------------
    // INVALID IDEMPOTENCY KEY
    // --------------------------------------------------

    @ExceptionHandler(InvalidIdempotencyKeyException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidIdempotencyKey(
            InvalidIdempotencyKeyException ex,
            HttpServletRequest request
    ) {
        logClientException(
                "INVALID_IDEMPOTENCY_KEY",
                HttpStatus.BAD_REQUEST,
                request,
                ex
        );

        return buildResponse(
                HttpStatus.BAD_REQUEST,
                ex.getMessage(),
                request
        );
    }

    // --------------------------------------------------
    // UNEXPECTED INTERNAL EXCEPTION
    // --------------------------------------------------

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpectedException(
            Exception ex,
            HttpServletRequest request
    ) {
        String previousCategory = MDC.get("errorCategory");
        String previousOutcome = MDC.get("outcome");

        try {
            MDC.put("errorCategory", "UNEXPECTED_ERROR");
            MDC.put("outcome", "FAILED");

            logger.error(
                    "Unexpected error occurred | method={} | path={} | exceptionType={}",
                    request.getMethod(),
                    request.getRequestURI(),
                    ex.getClass().getSimpleName(),
                    ex
            );

        } finally {
            restoreMdcValue("errorCategory", previousCategory);
            restoreMdcValue("outcome", previousOutcome);
        }

        return buildResponse(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "An unexpected internal error occurred.",
                request
        );
    }
}