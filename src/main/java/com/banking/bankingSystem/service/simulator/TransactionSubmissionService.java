package com.banking.bankingSystem.service.simulator;

import com.banking.bankingSystem.entity.Transaction;
import com.banking.bankingSystem.enums.TransactionStatus;
import com.banking.bankingSystem.service.TransactionProcessingService;
import com.banking.bankingSystem.service.simulator.model.SimulatedTransactionRequest;
import com.banking.bankingSystem.service.simulator.model.SimulationOutcome;
import com.banking.bankingSystem.service.simulator.model.TransactionExecutionResult;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;

@Service
public class TransactionSubmissionService {

    private final TransactionProcessingService transactionProcessingService;

    public TransactionSubmissionService(
            TransactionProcessingService transactionProcessingService) {
        this.transactionProcessingService = transactionProcessingService;
    }

    /**
     * Submits a transaction using the existing shared executor.
     * Retained for backward compatibility.
     */
    public CompletableFuture<TransactionExecutionResult> submit(
            SimulatedTransactionRequest request) {

        return submitInternal(request, null);
    }

    /**
     * Submits a transaction using the executor dedicated to this simulation.
     */
    public CompletableFuture<TransactionExecutionResult> submit(
            SimulatedTransactionRequest request,
            ThreadPoolExecutor executor) {

        Objects.requireNonNull(executor, "Simulation executor cannot be null.");

        return submitInternal(request, executor);
    }

    private CompletableFuture<TransactionExecutionResult> submitInternal(
            SimulatedTransactionRequest request,
            ThreadPoolExecutor executor) {

        Objects.requireNonNull(request, "Transaction request cannot be null.");

        long startTime = System.nanoTime();

        try {
            CompletableFuture<Transaction> transactionFuture =
                    switch (request.transactionType()) {

                        case DEPOSIT -> executor == null
                                ? transactionProcessingService.depositAsync(
                                request.idempotencyKey(),
                                request.destinationAccountId(),
                                request.amount())
                                : transactionProcessingService.depositAsync(
                                request.idempotencyKey(),
                                request.destinationAccountId(),
                                request.amount(),
                                executor);

                        case WITHDRAWAL -> executor == null
                                ? transactionProcessingService.withdrawAsync(
                                request.idempotencyKey(),
                                request.sourceAccountId(),
                                request.amount())
                                : transactionProcessingService.withdrawAsync(
                                request.idempotencyKey(),
                                request.sourceAccountId(),
                                request.amount(),
                                executor);

                        case TRANSFER -> executor == null
                                ? transactionProcessingService.transferAsync(
                                request.idempotencyKey(),
                                request.sourceAccountId(),
                                request.destinationAccountId(),
                                request.amount())
                                : transactionProcessingService.transferAsync(
                                request.idempotencyKey(),
                                request.sourceAccountId(),
                                request.destinationAccountId(),
                                request.amount(),
                                executor);
                    };

            return transactionFuture.handle((transaction, exception) -> {

                long latencyNanos = System.nanoTime() - startTime;

                if (exception != null) {
                    return createFailureResult(
                            request,
                            latencyNanos,
                            unwrapException(exception));
                }

                return createTransactionResult(
                        request,
                        transaction,
                        latencyNanos);
            });

        } catch (RuntimeException exception) {

            long latencyNanos = System.nanoTime() - startTime;

            return CompletableFuture.completedFuture(
                    createFailureResult(
                            request,
                            latencyNanos,
                            unwrapException(exception)));
        }
    }

    private TransactionExecutionResult createTransactionResult(
            SimulatedTransactionRequest request,
            Transaction transaction,
            long latencyNanos) {

        if (transaction == null || transaction.getStatus() == null) {
            return new TransactionExecutionResult(
                    request.idempotencyKey(),
                    request.transactionType(),
                    SimulationOutcome.EXCEPTIONAL,
                    null,
                    null,
                    latencyNanos,
                    "UnexpectedTransactionResult",
                    "Transaction or transaction status was null.",
                    Instant.now());
        }

        TransactionStatus status = transaction.getStatus();

        SimulationOutcome outcome = switch (status) {
            case SUCCESS -> SimulationOutcome.SUCCESS;
            case REJECTED -> SimulationOutcome.BUSINESS_REJECTED;
            case FAILED -> SimulationOutcome.PROCESSING_FAILED;
            case PENDING -> SimulationOutcome.EXCEPTIONAL;
        };

        return new TransactionExecutionResult(
                request.idempotencyKey(),
                request.transactionType(),
                outcome,
                transaction.getTransactionId(),
                status,
                latencyNanos,
                null,
                null,
                Instant.now());
    }

    private TransactionExecutionResult createFailureResult(
            SimulatedTransactionRequest request,
            long latencyNanos,
            Throwable exception) {

        SimulationOutcome outcome =
                containsRejectedExecutionException(exception)
                        ? SimulationOutcome.EXECUTOR_REJECTED
                        : SimulationOutcome.EXCEPTIONAL;

        return new TransactionExecutionResult(
                request.idempotencyKey(),
                request.transactionType(),
                outcome,
                null,
                null,
                latencyNanos,
                exception.getClass().getSimpleName(),
                exception.getMessage(),
                Instant.now());
    }

    private Throwable unwrapException(Throwable exception) {

        Throwable current = exception;

        while ((current instanceof CompletionException
                || current instanceof ExecutionException)
                && current.getCause() != null) {

            current = current.getCause();
        }

        return current;
    }

    private boolean containsRejectedExecutionException(Throwable exception) {

        Throwable current = exception;

        while (current != null) {

            if (current instanceof RejectedExecutionException) {
                return true;
            }

            current = current.getCause();
        }

        return false;
    }
}