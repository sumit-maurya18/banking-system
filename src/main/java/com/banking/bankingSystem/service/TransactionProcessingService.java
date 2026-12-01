package com.banking.bankingSystem.service;

import com.banking.bankingSystem.entity.Transaction;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;

@Service
public class TransactionProcessingService {

    private final ThreadPoolExecutor transactionExecutor;
    private final TransactionService transactionService;

    public TransactionProcessingService(
            @Qualifier("transactionExecutor")
            ThreadPoolExecutor transactionExecutor,
            TransactionService transactionService) {

        this.transactionExecutor = transactionExecutor;
        this.transactionService = transactionService;
    }

    public CompletableFuture<Transaction> depositAsync(
            Long accountId,
            BigDecimal amount) {

        return submitTransaction(
                () -> transactionService.deposit(accountId, amount)
        );
    }

    public CompletableFuture<Transaction> withdrawAsync(
            Long accountId,
            BigDecimal amount) {

        return submitTransaction(
                () -> transactionService.withdraw(accountId, amount)
        );
    }

    public CompletableFuture<Transaction> transferAsync(
            Long sourceAccountId,
            Long destinationAccountId,
            BigDecimal amount) {

        return submitTransaction(
                () -> transactionService.transfer(
                        sourceAccountId,
                        destinationAccountId,
                        amount
                )
        );
    }

    private CompletableFuture<Transaction> submitTransaction(
            TransactionTask task) {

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