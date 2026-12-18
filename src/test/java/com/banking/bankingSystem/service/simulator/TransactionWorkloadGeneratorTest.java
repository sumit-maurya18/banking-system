package com.banking.bankingSystem.service.simulator;

import com.banking.bankingSystem.enums.TransactionType;
import com.banking.bankingSystem.service.simulator.model.SimulatedTransactionRequest;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TransactionWorkloadGeneratorTest {

    private TransactionWorkloadGenerator generator;

    private final List<Long> accountIds =
            List.of(101L, 102L, 103L, 104L, 105L);

    @BeforeEach
    void setUp() {
        generator = new TransactionWorkloadGenerator();
    }

    @Test
    void generate_shouldCreateRequestedNumberOfTransactions() {

        List<SimulatedTransactionRequest> requests =
                generator.generate(100, accountIds);

        assertEquals(100, requests.size());
    }

    @Test
    void generate_shouldDistributeTransactionTypesEqually() {

        List<SimulatedTransactionRequest> requests =
                generator.generate(300, accountIds);

        long deposits = requests.stream()
                .filter(r -> r.transactionType() == TransactionType.DEPOSIT)
                .count();

        long withdrawals = requests.stream()
                .filter(r -> r.transactionType() == TransactionType.WITHDRAWAL)
                .count();

        long transfers = requests.stream()
                .filter(r -> r.transactionType() == TransactionType.TRANSFER)
                .count();

        assertEquals(100, deposits);
        assertEquals(100, withdrawals);
        assertEquals(100, transfers);
    }

    @Test
    void generate_shouldCreateUniqueIdempotencyKeys() {

        List<SimulatedTransactionRequest> requests =
                generator.generate(1000, accountIds);

        long uniqueKeys = requests.stream()
                .map(SimulatedTransactionRequest::idempotencyKey)
                .distinct()
                .count();

        assertEquals(1000, uniqueKeys);
    }

    @Test
    void generate_shouldGenerateValidAmounts() {

        List<SimulatedTransactionRequest> requests =
                generator.generate(1000, accountIds);

        for (SimulatedTransactionRequest request : requests) {

            assertTrue(
                    request.amount().compareTo(new BigDecimal("100.00")) >= 0
            );

            assertTrue(
                    request.amount().compareTo(new BigDecimal("10000.00")) <= 0
            );

            assertEquals(2, request.amount().scale());
        }
    }

    @Test
    void generate_shouldNeverCreateSameAccountTransfer() {

        List<SimulatedTransactionRequest> requests =
                generator.generate(300, accountIds);

        for (SimulatedTransactionRequest request : requests) {

            if (request.transactionType() == TransactionType.TRANSFER) {

                assertNotNull(request.sourceAccountId());
                assertNotNull(request.destinationAccountId());

                assertNotEquals(
                        request.sourceAccountId(),
                        request.destinationAccountId()
                );
            }
        }
    }

    @Test
    void generate_shouldAssignCorrectAccountFields() {

        List<SimulatedTransactionRequest> requests =
                generator.generate(300, accountIds);

        for (SimulatedTransactionRequest request : requests) {

            switch (request.transactionType()) {

                case DEPOSIT -> {
                    assertNull(request.sourceAccountId());
                    assertNotNull(request.destinationAccountId());
                }

                case WITHDRAWAL -> {
                    assertNotNull(request.sourceAccountId());
                    assertNull(request.destinationAccountId());
                }

                case TRANSFER -> {
                    assertNotNull(request.sourceAccountId());
                    assertNotNull(request.destinationAccountId());
                }
            }
        }
    }

    @Test
    void generate_shouldRejectZeroTransactions() {

        assertThrows(
                IllegalArgumentException.class,
                () -> generator.generate(0, accountIds)
        );
    }

    @Test
    void generate_shouldRejectEmptyAccounts() {

        assertThrows(
                IllegalArgumentException.class,
                () -> generator.generate(100, List.of())
        );
    }

    @Test
    void generate_shouldRejectNullAccounts() {

        assertThrows(
                IllegalArgumentException.class,
                () -> generator.generate(100, null)
        );
    }

    @Test
    void generate_shouldRejectDuplicateAccountIds() {

        assertThrows(
                IllegalArgumentException.class,
                () -> generator.generate(
                        100,
                        List.of(101L, 102L, 101L)
                )
        );
    }

    @Test
    void generate_shouldRejectSingleAccount() {

        assertThrows(
                IllegalArgumentException.class,
                () -> generator.generate(100, List.of(101L))
        );
    }
}