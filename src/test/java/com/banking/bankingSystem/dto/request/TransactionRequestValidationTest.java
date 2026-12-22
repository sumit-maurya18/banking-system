
package com.banking.bankingSystem.dto.request;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class TransactionRequestValidationTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        validatorFactory.close();
    }

    @Test
    void validWithdrawalRequest_shouldPassValidation() {
        WithdrawalRequest request = new WithdrawalRequest(
                1L, new BigDecimal("200.00")
        );

        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void validTransferRequest_shouldPassValidation() {
        TransferRequest request = new TransferRequest(
                1L, "2000000000000002", new BigDecimal("100.00")
        );

        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void transferRequestWithNullDestination_shouldFailValidation() {
        TransferRequest request = new TransferRequest(
                1L, null, new BigDecimal("100.00")
        );

        assertThat(validator.validate(request))
                .anySatisfy(violation ->
                        assertThat(violation.getPropertyPath().toString())
                                .isEqualTo("destinationAccountNumber"));
    }

    @Test
    void transferRequestWithBlankDestination_shouldFailValidation() {
        TransferRequest request = new TransferRequest(
                1L, "   ", new BigDecimal("100.00")
        );

        assertThat(validator.validate(request))
                .anySatisfy(violation ->
                        assertThat(violation.getPropertyPath().toString())
                                .isEqualTo("destinationAccountNumber"));
    }

    @Test
    void transferRequestWithNegativeAmount_shouldFailValidation() {
        TransferRequest request = new TransferRequest(
                1L, "2000000000000002", new BigDecimal("-100.00")
        );

        assertThat(validator.validate(request))
                .anySatisfy(violation ->
                        assertThat(violation.getPropertyPath().toString())
                                .isEqualTo("amount"));
    }
}