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

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    @Test
    void validDepositRequest_shouldPassValidation() {
        DepositRequest request = new DepositRequest(
                1L, new BigDecimal("500.00")
        );

        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void depositRequestWithNullAccountId_shouldFailValidation() {
        DepositRequest request = new DepositRequest(
                null, new BigDecimal("500.00")
        );

        assertThat(validator.validate(request))
                .anySatisfy(violation ->
                        assertThat(violation.getPropertyPath().toString())
                                .isEqualTo("accountId"));
    }

    @Test
    void depositRequestWithNonPositiveAmount_shouldFailValidation() {
        DepositRequest request = new DepositRequest(
                1L, BigDecimal.ZERO
        );

        assertThat(validator.validate(request))
                .anySatisfy(violation ->
                        assertThat(violation.getPropertyPath().toString())
                                .isEqualTo("amount"));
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
                1L, 2L, new BigDecimal("100.00")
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
                                .isEqualTo("destinationAccountId"));
    }

    @Test
    void transferRequestWithNegativeAmount_shouldFailValidation() {
        TransferRequest request = new TransferRequest(
                1L, 2L, new BigDecimal("-100.00")
        );

        assertThat(validator.validate(request))
                .anySatisfy(violation ->
                        assertThat(violation.getPropertyPath().toString())
                                .isEqualTo("amount"));
    }
}