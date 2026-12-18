package com.banking.bankingSystem.service.simulator;

import com.banking.bankingSystem.entity.Transaction;
import com.banking.bankingSystem.enums.TransactionStatus;
import com.banking.bankingSystem.enums.TransactionType;
import com.banking.bankingSystem.service.TransactionProcessingService;
import com.banking.bankingSystem.service.simulator.model.SimulatedTransactionRequest;
import com.banking.bankingSystem.service.simulator.model.SimulationOutcome;
import com.banking.bankingSystem.service.simulator.model.TransactionExecutionResult;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TransactionSubmissionServiceTest {

    private TransactionProcessingService processingService;
    private TransactionSubmissionService submissionService;

    @BeforeEach
    void setUp() {
        processingService = mock(TransactionProcessingService.class);

        submissionService =
                new TransactionSubmissionService(processingService);
    }

    @Test
    void submit_shouldProcessSuccessfulDeposit() {

        SimulatedTransactionRequest request =
                request(TransactionType.DEPOSIT);

        when(processingService.depositAsync(
                request.idempotencyKey(),
                request.destinationAccountId(),
                request.amount()
        )).thenReturn(CompletableFuture.completedFuture(
                transaction(TransactionStatus.SUCCESS)
        ));

        TransactionExecutionResult result =
                submissionService.submit(request).join();

        assertEquals(SimulationOutcome.SUCCESS, result.outcome());
        assertEquals("TX-1001", result.transactionId());
        assertEquals(TransactionStatus.SUCCESS, result.transactionStatus());

        verify(processingService).depositAsync(
                request.idempotencyKey(),
                request.destinationAccountId(),
                request.amount()
        );
    }

    @Test
    void submit_shouldProcessSuccessfulWithdrawal() {

        SimulatedTransactionRequest request =
                request(TransactionType.WITHDRAWAL);

        when(processingService.withdrawAsync(
                request.idempotencyKey(),
                request.sourceAccountId(),
                request.amount()
        )).thenReturn(CompletableFuture.completedFuture(
                transaction(TransactionStatus.SUCCESS)
        ));

        TransactionExecutionResult result =
                submissionService.submit(request).join();

        assertEquals(SimulationOutcome.SUCCESS, result.outcome());

        verify(processingService).withdrawAsync(
                request.idempotencyKey(),
                request.sourceAccountId(),
                request.amount()
        );
    }

    @Test
    void submit_shouldProcessSuccessfulTransfer() {

        SimulatedTransactionRequest request =
                request(TransactionType.TRANSFER);

        when(processingService.transferAsync(
                request.idempotencyKey(),
                request.sourceAccountId(),
                request.destinationAccountId(),
                request.amount()
        )).thenReturn(CompletableFuture.completedFuture(
                transaction(TransactionStatus.SUCCESS)
        ));

        TransactionExecutionResult result =
                submissionService.submit(request).join();

        assertEquals(SimulationOutcome.SUCCESS, result.outcome());

        verify(processingService).transferAsync(
                request.idempotencyKey(),
                request.sourceAccountId(),
                request.destinationAccountId(),
                request.amount()
        );
    }

    @Test
    void submit_shouldClassifyRejectedTransactionAsBusinessRejected() {

        SimulatedTransactionRequest request =
                request(TransactionType.DEPOSIT);

        when(processingService.depositAsync(any(), any(), any()))
                .thenReturn(CompletableFuture.completedFuture(
                        transaction(TransactionStatus.REJECTED)
                ));

        TransactionExecutionResult result =
                submissionService.submit(request).join();

        assertEquals(
                SimulationOutcome.BUSINESS_REJECTED,
                result.outcome()
        );

        assertEquals(
                TransactionStatus.REJECTED,
                result.transactionStatus()
        );
    }

    @Test
    void submit_shouldClassifyFailedTransactionAsProcessingFailed() {

        SimulatedTransactionRequest request =
                request(TransactionType.DEPOSIT);

        when(processingService.depositAsync(any(), any(), any()))
                .thenReturn(CompletableFuture.completedFuture(
                        transaction(TransactionStatus.FAILED)
                ));

        TransactionExecutionResult result =
                submissionService.submit(request).join();

        assertEquals(
                SimulationOutcome.PROCESSING_FAILED,
                result.outcome()
        );
    }

    @Test
    void submit_shouldClassifyExecutorRejection() {

        SimulatedTransactionRequest request =
                request(TransactionType.DEPOSIT);

        when(processingService.depositAsync(any(), any(), any()))
                .thenReturn(CompletableFuture.failedFuture(
                        new RejectedExecutionException(
                                "Executor capacity exceeded."
                        )
                ));

        TransactionExecutionResult result =
                submissionService.submit(request).join();

        assertEquals(
                SimulationOutcome.EXECUTOR_REJECTED,
                result.outcome()
        );

        assertEquals(
                "RejectedExecutionException",
                result.errorType()
        );
    }

    @Test
    void submit_shouldClassifyExceptionalCompletion() {

        SimulatedTransactionRequest request =
                request(TransactionType.DEPOSIT);

        when(processingService.depositAsync(any(), any(), any()))
                .thenReturn(CompletableFuture.failedFuture(
                        new IllegalStateException("Processing error.")
                ));

        TransactionExecutionResult result =
                submissionService.submit(request).join();

        assertEquals(
                SimulationOutcome.EXCEPTIONAL,
                result.outcome()
        );

        assertEquals(
                "IllegalStateException",
                result.errorType()
        );
    }

    @Test
    void submit_shouldClassifyNullTransactionAsExceptional() {

        SimulatedTransactionRequest request =
                request(TransactionType.DEPOSIT);

        when(processingService.depositAsync(any(), any(), any()))
                .thenReturn(CompletableFuture.completedFuture(null));

        TransactionExecutionResult result =
                submissionService.submit(request).join();

        assertEquals(
                SimulationOutcome.EXCEPTIONAL,
                result.outcome()
        );

        assertEquals(
                "UnexpectedTransactionResult",
                result.errorType()
        );
    }

    @Test
    void submit_shouldClassifyNullTransactionStatusAsExceptional() {

        SimulatedTransactionRequest request =
                request(TransactionType.DEPOSIT);

        when(processingService.depositAsync(any(), any(), any()))
                .thenReturn(CompletableFuture.completedFuture(
                        transaction(null)
                ));

        TransactionExecutionResult result =
                submissionService.submit(request).join();

        assertEquals(
                SimulationOutcome.EXCEPTIONAL,
                result.outcome()
        );
    }

    @Test
    void submit_shouldClassifyPendingTransactionAsExceptional() {

        SimulatedTransactionRequest request =
                request(TransactionType.DEPOSIT);

        when(processingService.depositAsync(any(), any(), any()))
                .thenReturn(CompletableFuture.completedFuture(
                        transaction(TransactionStatus.PENDING)
                ));

        TransactionExecutionResult result =
                submissionService.submit(request).join();

        assertEquals(
                SimulationOutcome.EXCEPTIONAL,
                result.outcome()
        );
    }

    @Test
    void submit_shouldMeasureNonNegativeLatency() {

        SimulatedTransactionRequest request =
                request(TransactionType.DEPOSIT);

        when(processingService.depositAsync(any(), any(), any()))
                .thenReturn(CompletableFuture.completedFuture(
                        transaction(TransactionStatus.SUCCESS)
                ));

        TransactionExecutionResult result =
                submissionService.submit(request).join();

        assertTrue(result.latencyNanos() >= 0);
        assertNotNull(result.completedAt());
    }

    private SimulatedTransactionRequest request(
            TransactionType transactionType) {

        return new SimulatedTransactionRequest(
                "SIM-TEST-KEY",
                transactionType,
                101L,
                102L,
                new BigDecimal("500.00")
        );
    }

    private Transaction transaction(TransactionStatus status) {

        Transaction transaction = new Transaction();
        transaction.setTransactionId("TX-1001");
        transaction.setStatus(status);

        return transaction;
    }
}