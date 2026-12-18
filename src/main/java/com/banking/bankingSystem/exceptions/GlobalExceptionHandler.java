package com.banking.bankingSystem.exceptions;

import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.web.server.ResponseStatusException;

import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import com.banking.bankingSystem.exceptions.InvalidIdempotencyKeyException;
import com.banking.bankingSystem.exceptions.IdempotencyKeyReuseException;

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
    // ACCOUNT NOT FOUND
    // --------------------------------------------------

    @ExceptionHandler(AccountNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleAccountNotFound(
            AccountNotFoundException ex,
            HttpServletRequest request
    ) {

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
            HttpServletRequest request
    ) {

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
            HttpServletRequest request
    ) {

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
                ex.getReason() != null ? ex.getReason() : status.getReasonPhrase(),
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

        logger.error(
                "Unexpected error occurred at endpoint: {}",
                request.getRequestURI(),
                ex
        );

        return buildResponse(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "An unexpected internal error occurred.",
                request
        );
    }

    @ExceptionHandler(InvalidIdempotencyKeyException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidIdempotencyKey(
            InvalidIdempotencyKeyException ex,
            HttpServletRequest request
    ) {

        return buildResponse(
                HttpStatus.BAD_REQUEST,
                ex.getMessage(),
                request
        );
    }
}