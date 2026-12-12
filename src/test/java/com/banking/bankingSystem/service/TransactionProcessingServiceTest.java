package com.banking.bankingSystem.service;

import com.banking.bankingSystem.entity.Transaction;
import com.banking.bankingSystem.service.idempotency.IdempotencyCoordinator;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class TransactionProcessingServiceTest {

    private IdempotencyCoordinator idempotencyCoordinator;
    private ThreadPoolExecutor executor;
    private TransactionProcessingService processingService;

    @BeforeEach
    void setUp() {

        idempotencyCoordinator = mock(IdempotencyCoordinator.class);

        executor = new ThreadPoolExecutor(
                1,
                1,
                0L,
                TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(10)
        );

        processingService = new TransactionProcessingService(
                executor,
                idempotencyCoordinator
        );
    }

    @AfterEach
    void tearDown() throws InterruptedException {

        executor.shutdownNow();

        executor.awaitTermination(5, TimeUnit.SECONDS);
    }

    @Test
    void depositAsync_shouldDelegateToIdempotencyCoordinator()
            throws Exception {

        String key = "deposit-request-123";

        Transaction expectedTransaction = new Transaction();

        when(idempotencyCoordinator.deposit(
                key,
                1L,
                new BigDecimal("500.00")
        )).thenReturn(expectedTransaction);

        CompletableFuture<Transaction> future =
                processingService.depositAsync(
                        key,
                        1L,
                        new BigDecimal("500.00")
                );

        Transaction actualTransaction =
                future.get(5, TimeUnit.SECONDS);

        assertThat(actualTransaction).isSameAs(expectedTransaction);

        verify(idempotencyCoordinator).deposit(
                key,
                1L,
                new BigDecimal("500.00")
        );
    }

    @Test
    void withdrawAsync_shouldDelegateToIdempotencyCoordinator()
            throws Exception {

        String key = "withdraw-request-123";

        Transaction expectedTransaction = new Transaction();

        when(idempotencyCoordinator.withdraw(
                key,
                1L,
                new BigDecimal("200.00")
        )).thenReturn(expectedTransaction);

        CompletableFuture<Transaction> future =
                processingService.withdrawAsync(
                        key,
                        1L,
                        new BigDecimal("200.00")
                );

        Transaction actualTransaction =
                future.get(5, TimeUnit.SECONDS);

        assertThat(actualTransaction).isSameAs(expectedTransaction);

        verify(idempotencyCoordinator).withdraw(
                key,
                1L,
                new BigDecimal("200.00")
        );
    }

    @Test
    void transferAsync_shouldDelegateToIdempotencyCoordinator()
            throws Exception {

        String key = "transfer-request-123";

        Transaction expectedTransaction = new Transaction();

        when(idempotencyCoordinator.transfer(
                key,
                1L,
                2L,
                new BigDecimal("300.00")
        )).thenReturn(expectedTransaction);

        CompletableFuture<Transaction> future =
                processingService.transferAsync(
                        key,
                        1L,
                        2L,
                        new BigDecimal("300.00")
                );

        Transaction actualTransaction =
                future.get(5, TimeUnit.SECONDS);

        assertThat(actualTransaction).isSameAs(expectedTransaction);

        verify(idempotencyCoordinator).transfer(
                key,
                1L,
                2L,
                new BigDecimal("300.00")
        );
    }

    @Test
    void depositAsync_shouldCompleteExceptionallyWhenCoordinatorFails()
            throws Exception {

        String key = "deposit-request-456";

        IllegalStateException expectedException =
                new IllegalStateException("Transaction processing failed.");

        when(idempotencyCoordinator.deposit(
                key,
                1L,
                new BigDecimal("500.00")
        )).thenThrow(expectedException);

        CompletableFuture<Transaction> future =
                processingService.depositAsync(
                        key,
                        1L,
                        new BigDecimal("500.00")
                );

        assertThatThrownBy(() ->
                future.get(5, TimeUnit.SECONDS)
        )
                .isInstanceOf(ExecutionException.class)
                .hasCause(expectedException);

        verify(idempotencyCoordinator).deposit(
                key,
                1L,
                new BigDecimal("500.00")
        );
    }

    @Test
    void depositAsync_shouldReturnFailedFutureWhenExecutorRejectsTask() {

        executor.shutdown();

        CompletableFuture<Transaction> future =
                processingService.depositAsync(
                        "deposit-request-789",
                        1L,
                        new BigDecimal("500.00")
                );

        assertThat(future.isCompletedExceptionally()).isTrue();

        assertThatThrownBy(future::join)
                .isInstanceOf(
                        java.util.concurrent.CompletionException.class
                )
                .hasCauseInstanceOf(RejectedExecutionException.class);

        verifyNoInteractions(idempotencyCoordinator);
    }
}