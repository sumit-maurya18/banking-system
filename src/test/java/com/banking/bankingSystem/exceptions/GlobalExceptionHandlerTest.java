package com.banking.bankingSystem.exceptions;

import jakarta.persistence.OptimisticLockException;
import org.springframework.dao.DataIntegrityViolationException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;
    private MockHttpServletRequest request;

    @BeforeEach
    void setUp() {

        handler = new GlobalExceptionHandler();

        request = new MockHttpServletRequest();
        request.setRequestURI("/api/test");
    }

    // --------------------------------------------------
    // ACCOUNT NOT FOUND
    // --------------------------------------------------

    @Test
    void handleAccountNotFound_shouldReturn404() {

        AccountNotFoundException exception =
                new AccountNotFoundException("Account not found");

        ResponseEntity<Map<String, Object>> response =
                handler.handleAccountNotFound(exception, request);

        assertThat(response.getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        assertThat(response.getBody())
                .containsEntry("message", "Account not found");
    }

    // --------------------------------------------------
    // ACCOUNT NOT ACTIVE
    // --------------------------------------------------

    @Test
    void handleAccountNotActive_shouldReturn409() {

        AccountNotActiveException exception =
                new AccountNotActiveException("Account is inactive");

        ResponseEntity<Map<String, Object>> response =
                handler.handleAccountNotActive(exception, request);

        assertThat(response.getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);

        assertThat(response.getBody())
                .containsEntry("message", "Account is inactive");
    }

    // --------------------------------------------------
    // ACCOUNT OWNERSHIP VIOLATION
    // --------------------------------------------------

    @Test
    void handleAccountOwnership_shouldReturn403() {

        AccountOwnershipException exception =
                new AccountOwnershipException("Unauthorized access");

        ResponseEntity<Map<String, Object>> response =
                handler.handleAccountOwnership(exception, request);

        assertThat(response.getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        assertThat(response.getBody())
                .containsEntry("message", "Unauthorized access");
    }

    // --------------------------------------------------
    // INVALID TRANSACTION AMOUNT
    // --------------------------------------------------

    @Test
    void handleInvalidAmount_shouldReturn400() {

        InvalidTransactionAmountException exception =
                new InvalidTransactionAmountException("Invalid amount");

        ResponseEntity<Map<String, Object>> response =
                handler.handleInvalidAmount(exception, request);

        assertThat(response.getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        assertThat(response.getBody())
                .containsEntry("message", "Invalid amount");
    }

    // --------------------------------------------------
    // OPTIMISTIC LOCKING CONFLICT
    // --------------------------------------------------

    @Test
    void handleOptimisticLockingFailure_shouldReturn409() {

        OptimisticLockException exception =
                new OptimisticLockException("Concurrent modification");

        ResponseEntity<Map<String, Object>> response =
                handler.handleOptimisticLocking(exception, request);

        assertThat(response.getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);

        assertThat(response.getBody())
                .containsEntry(
                        "message",
                        "The account was modified by another transaction. "
                                + "Please retry the operation."
                );
    }

    // --------------------------------------------------
    // DATABASE CONSTRAINT VIOLATION
    // --------------------------------------------------

    @Test
    void handleDataIntegrityViolation_shouldReturn409() {

        DataIntegrityViolationException exception =
                new DataIntegrityViolationException("Constraint violation");

        ResponseEntity<Map<String, Object>> response =
                handler.handleDataIntegrityViolation(exception, request);

        assertThat(response.getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);

        assertThat(response.getBody())
                .containsEntry(
                        "message",
                        "The operation violates a database constraint."
                );
    }

    // --------------------------------------------------
    // REQUEST VALIDATION FAILURE
    // --------------------------------------------------

    @Test
    void handleValidationFailure_shouldReturn400()
            throws NoSuchMethodException {

        Object target = new Object();

        BindingResult bindingResult =
                new BeanPropertyBindingResult(target, "request");

        bindingResult.addError(
                new FieldError(
                        "request",
                        "amount",
                        "Amount must be greater than zero"
                )
        );

        MethodParameter methodParameter =
                new MethodParameter(
                        TestValidationController.class
                                .getDeclaredMethod(
                                        "testMethod",
                                        String.class
                                ),
                        0
                );

        MethodArgumentNotValidException exception =
                new MethodArgumentNotValidException(
                        methodParameter,
                        bindingResult
                );

        ResponseEntity<Map<String, Object>> response =
                handler.handleValidationFailure(exception, request);

        assertThat(response.getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        assertThat(response.getBody())
                .containsEntry(
                        "message",
                        "amount: Amount must be greater than zero"
                );
    }

    // --------------------------------------------------
    // UNEXPECTED INTERNAL EXCEPTION
    // --------------------------------------------------

    @Test
    void handleUnexpectedException_shouldReturn500() {

        Exception exception =
                new RuntimeException("Internal database error");

        ResponseEntity<Map<String, Object>> response =
                handler.handleUnexpectedException(exception, request);

        assertThat(response.getStatusCode())
                .isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);

        assertThat(response.getBody())
                .containsEntry(
                        "message",
                        "An unexpected internal error occurred."
                );
    }

    // --------------------------------------------------
    // COMMON ERROR RESPONSE STRUCTURE
    // --------------------------------------------------

    @Test
    void response_shouldContainRequiredFields() {

        AccountNotFoundException exception =
                new AccountNotFoundException("Account not found");

        ResponseEntity<Map<String, Object>> response =
                handler.handleAccountNotFound(exception, request);

        assertThat(response.getBody())
                .containsKeys(
                        "timestamp",
                        "status",
                        "error",
                        "message",
                        "path"
                );

        assertThat(response.getBody())
                .containsEntry("status", 404);

        assertThat(response.getBody())
                .containsEntry("path", "/api/test");

        assertThat(response.getBody().get("timestamp"))
                .isNotNull();
    }

    // --------------------------------------------------
    // TEST VALIDATION CONTROLLER
    // --------------------------------------------------

    private static class TestValidationController {

        public void testMethod(String amount) {
        }
    }
}