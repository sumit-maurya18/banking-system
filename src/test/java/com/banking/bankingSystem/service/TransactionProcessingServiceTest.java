package com.banking.bankingSystem.service;

import com.banking.bankingSystem.entity.Transaction;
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

    private TransactionService transactionService;
    private ThreadPoolExecutor executor;
    private TransactionProcessingService processingService;

    @BeforeEach
    void setUp() {

        transactionService = mock(TransactionService.class);

        executor = new ThreadPoolExecutor(
                1,
                1,
                0L,
                TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(10)
        );

        processingService = new TransactionProcessingService(
                executor,
                transactionService
        );
    }

    @AfterEach
    void tearDown() throws InterruptedException {

        executor.shutdownNow();

        executor.awaitTermination(5, TimeUnit.SECONDS);
    }

    @Test
    void depositAsync_shouldDelegateToTransactionService()
            throws Exception {

        Transaction expectedTransaction = new Transaction();

        when(transactionService.deposit(
                1L,
                new BigDecimal("500.00")
        )).thenReturn(expectedTransaction);

        CompletableFuture<Transaction> future =
                processingService.depositAsync(
                        1L,
                        new BigDecimal("500.00")
                );

        Transaction actualTransaction =
                future.get(5, TimeUnit.SECONDS);

        assertThat(actualTransaction).isSameAs(expectedTransaction);

        verify(transactionService).deposit(
                1L,
                new BigDecimal("500.00")
        );
    }

    @Test
    void withdrawAsync_shouldDelegateToTransactionService()
            throws Exception {

        Transaction expectedTransaction = new Transaction();

        when(transactionService.withdraw(
                1L,
                new BigDecimal("200.00")
        )).thenReturn(expectedTransaction);

        CompletableFuture<Transaction> future =
                processingService.withdrawAsync(
                        1L,
                        new BigDecimal("200.00")
                );

        Transaction actualTransaction =
                future.get(5, TimeUnit.SECONDS);

        assertThat(actualTransaction).isSameAs(expectedTransaction);

        verify(transactionService).withdraw(
                1L,
                new BigDecimal("200.00")
        );
    }

    @Test
    void transferAsync_shouldDelegateToTransactionService()
            throws Exception {

        Transaction expectedTransaction = new Transaction();

        when(transactionService.transfer(
                1L,
                2L,
                new BigDecimal("300.00")
        )).thenReturn(expectedTransaction);

        CompletableFuture<Transaction> future =
                processingService.transferAsync(
                        1L,
                        2L,
                        new BigDecimal("300.00")
                );

        Transaction actualTransaction =
                future.get(5, TimeUnit.SECONDS);

        assertThat(actualTransaction).isSameAs(expectedTransaction);

        verify(transactionService).transfer(
                1L,
                2L,
                new BigDecimal("300.00")
        );
    }

    @Test
    void depositAsync_shouldCompleteExceptionallyWhenServiceFails()
            throws Exception {

        IllegalStateException expectedException =
                new IllegalStateException("Transaction processing failed.");

        when(transactionService.deposit(
                1L,
                new BigDecimal("500.00")
        )).thenThrow(expectedException);

        CompletableFuture<Transaction> future =
                processingService.depositAsync(
                        1L,
                        new BigDecimal("500.00")
                );

        assertThatThrownBy(() ->
                future.get(5, TimeUnit.SECONDS)
        )
                .isInstanceOf(ExecutionException.class)
                .hasCause(expectedException);

        verify(transactionService).deposit(
                1L,
                new BigDecimal("500.00")
        );
    }


    @Test
    void depositAsync_shouldReturnFailedFutureWhenExecutorRejectsTask() {

        executor.shutdown();

        CompletableFuture<Transaction> future =
                processingService.depositAsync(
                        1L,
                        new BigDecimal("500.00")
                );

        assertThat(future.isCompletedExceptionally()).isTrue();

        assertThatThrownBy(future::join)
                .isInstanceOf(java.util.concurrent.CompletionException.class)
                .hasCauseInstanceOf(RejectedExecutionException.class);

        verifyNoInteractions(transactionService);
    }
}