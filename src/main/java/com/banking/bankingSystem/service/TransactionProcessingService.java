package com.banking.bankingSystem.service;

import com.banking.bankingSystem.entity.Transaction;
import com.banking.bankingSystem.service.idempotency.IdempotencyCoordinator;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;

@Service
public class TransactionProcessingService {

    private final ThreadPoolExecutor transactionExecutor;
    private final IdempotencyCoordinator idempotencyCoordinator;

    public TransactionProcessingService(
            @Qualifier("transactionExecutor")
            ThreadPoolExecutor transactionExecutor,
            IdempotencyCoordinator idempotencyCoordinator
    ) {
        this.transactionExecutor = transactionExecutor;
        this.idempotencyCoordinator = idempotencyCoordinator;
    }

    // --------------------------------------------------
    // ASYNCHRONOUS DEPOSIT
    // --------------------------------------------------

    public CompletableFuture<Transaction> depositAsync(
            String idempotencyKey,
            Long accountId,
            BigDecimal amount
    ) {

        return submitTransaction(
                () -> idempotencyCoordinator.deposit(
                        idempotencyKey,
                        accountId,
                        amount
                )
        );
    }

    // --------------------------------------------------
    // ASYNCHRONOUS WITHDRAWAL
    // --------------------------------------------------

    public CompletableFuture<Transaction> withdrawAsync(
            String idempotencyKey,
            Long accountId,
            BigDecimal amount
    ) {

        return submitTransaction(
                () -> idempotencyCoordinator.withdraw(
                        idempotencyKey,
                        accountId,
                        amount
                )
        );
    }

    // --------------------------------------------------
    // ASYNCHRONOUS ACCOUNT-TO-ACCOUNT TRANSFER
    // --------------------------------------------------

    public CompletableFuture<Transaction> transferAsync(
            String idempotencyKey,
            Long sourceAccountId,
            Long destinationAccountId,
            BigDecimal amount
    ) {

        return submitTransaction(
                () -> idempotencyCoordinator.transfer(
                        idempotencyKey,
                        sourceAccountId,
                        destinationAccountId,
                        amount
                )
        );
    }

    // --------------------------------------------------
    // TRANSACTION SUBMISSION
    // --------------------------------------------------

    private CompletableFuture<Transaction> submitTransaction(
            TransactionTask task
    ) {

        try {

            return CompletableFuture.supplyAsync(
                    task::execute,
                    transactionExecutor
            );

        } catch (RejectedExecutionException exception) {

            return CompletableFuture.failedFuture(exception);
        }
    }

    @FunctionalInterface
    private interface TransactionTask {
        Transaction execute();
    }
}