package com.banking.bankingSystem.service;

import com.banking.bankingSystem.entity.Transaction;
import com.banking.bankingSystem.service.idempotency.IdempotencyCoordinator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;

@Service
public class TransactionProcessingService {

    private static final Logger logger =
            LoggerFactory.getLogger(TransactionProcessingService.class);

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

    // Existing customer-facing method.
    // Uses the shared production transaction executor.
    public CompletableFuture<Transaction> depositAsync(
            String idempotencyKey,
            Long accountId,
            BigDecimal amount
    ) {
        return depositAsync(
                idempotencyKey,
                accountId,
                amount,
                transactionExecutor
        );
    }

    // Executor-aware method for simulator and benchmark workloads.
    public CompletableFuture<Transaction> depositAsync(
            String idempotencyKey,
            Long accountId,
            BigDecimal amount,
            ThreadPoolExecutor executor
    ) {
        return submitTransaction(
                () -> idempotencyCoordinator.deposit(
                        idempotencyKey,
                        accountId,
                        amount
                ),
                "DEPOSIT",
                String.valueOf(accountId),
                executor
        );
    }

    // --------------------------------------------------
    // ASYNCHRONOUS WITHDRAWAL
    // --------------------------------------------------

    // Existing customer-facing method.
    public CompletableFuture<Transaction> withdrawAsync(
            String idempotencyKey,
            Long accountId,
            BigDecimal amount
    ) {
        return withdrawAsync(
                idempotencyKey,
                accountId,
                amount,
                transactionExecutor
        );
    }

    // Executor-aware method for simulator and benchmark workloads.
    public CompletableFuture<Transaction> withdrawAsync(
            String idempotencyKey,
            Long accountId,
            BigDecimal amount,
            ThreadPoolExecutor executor
    ) {
        return submitTransaction(
                () -> idempotencyCoordinator.withdraw(
                        idempotencyKey,
                        accountId,
                        amount
                ),
                "WITHDRAWAL",
                String.valueOf(accountId),
                executor
        );
    }

    // --------------------------------------------------
    // ASYNCHRONOUS ACCOUNT-TO-ACCOUNT TRANSFER
    // --------------------------------------------------

    // Existing customer-facing method.
    public CompletableFuture<Transaction> transferAsync(
            String idempotencyKey,
            Long sourceAccountId,
            Long destinationAccountId,
            BigDecimal amount
    ) {
        return transferAsync(
                idempotencyKey,
                sourceAccountId,
                destinationAccountId,
                amount,
                transactionExecutor
        );
    }

    // Executor-aware method for simulator and benchmark workloads.
    public CompletableFuture<Transaction> transferAsync(
            String idempotencyKey,
            Long sourceAccountId,
            Long destinationAccountId,
            BigDecimal amount,
            ThreadPoolExecutor executor
    ) {
        return submitTransaction(
                () -> idempotencyCoordinator.transfer(
                        idempotencyKey,
                        sourceAccountId,
                        destinationAccountId,
                        amount
                ),
                "TRANSFER",
                "source=" + sourceAccountId
                        + ",destination=" + destinationAccountId,
                executor
        );
    }

    // --------------------------------------------------
    // TRANSACTION SUBMISSION
    // --------------------------------------------------

    // Backward-compatible internal method.
    // Existing callers continue using the shared executor.
    private CompletableFuture<Transaction> submitTransaction(
            TransactionTask task,
            String operation,
            String accountRef
    ) {
        return submitTransaction(
                task,
                operation,
                accountRef,
                transactionExecutor
        );
    }

    // Executor-aware submission method.
    // All transaction execution paths use this implementation.
    private CompletableFuture<Transaction> submitTransaction(
            TransactionTask task,
            String operation,
            String accountRef,
            ThreadPoolExecutor executor
    ) {
        Objects.requireNonNull(task, "Transaction task cannot be null.");
        Objects.requireNonNull(executor, "Transaction executor cannot be null.");

        // Capture the submitting thread's context.
        // This preserves simulationId and other request context.
        Map<String, String> capturedContext =
                MDC.getCopyOfContextMap();

        try {

            return CompletableFuture.supplyAsync(() -> {

                // Preserve any context already present on this worker.
                Map<String, String> previousContext =
                        MDC.getCopyOfContextMap();

                long startTime = System.nanoTime();

                try {

                    // Remove context left by a previous worker task.
                    MDC.clear();

                    // Restore context captured from the submitting thread.
                    if (capturedContext != null) {
                        MDC.setContextMap(capturedContext);
                    }

                    // Initialize current transaction context.
                    MDC.put("operation", operation);
                    MDC.put("accountRef", accountRef);

                    // Remove transaction-specific values inherited
                    // from the submitting thread.
                    MDC.remove("transactionId");
                    MDC.remove("outcome");
                    MDC.remove("durationMs");
                    MDC.remove("errorCategory");

                    Transaction transaction = task.execute();

                    long durationMs =
                            (System.nanoTime() - startTime) / 1_000_000;

                    // Make duration available to the Logback pattern.
                    MDC.put("durationMs", String.valueOf(durationMs));

                    if (transaction == null) {

                        MDC.put("outcome", "FAILED");
                        MDC.put("errorCategory", "NULL_TRANSACTION_RESULT");

                        logger.error(
                                "Transaction execution returned null. " +
                                        "operation={}, durationMs={}",
                                operation,
                                durationMs
                        );

                        return null;
                    }

                    // Attach the generated transaction ID when available.
                    if (transaction.getTransactionId() != null) {
                        MDC.put(
                                "transactionId",
                                transaction.getTransactionId()
                        );
                    }

                    if (transaction.getStatus() == null) {

                        MDC.put("outcome", "FAILED");
                        MDC.put(
                                "errorCategory",
                                "MISSING_TRANSACTION_STATUS"
                        );

                        logger.error(
                                "Transaction execution returned without a status. " +
                                        "operation={}, durationMs={}",
                                operation,
                                durationMs
                        );

                    } else {

                        String status = transaction.getStatus().name();

                        MDC.put("outcome", status);

                        if ("SUCCESS".equals(status)) {

                            logger.info(
                                    "Transaction completed successfully. " +
                                            "operation={}, outcome={}, durationMs={}",
                                    operation,
                                    status,
                                    durationMs
                            );

                        } else if ("REJECTED".equals(status)) {

                            logger.warn(
                                    "Transaction rejected. " +
                                            "operation={}, outcome={}, durationMs={}",
                                    operation,
                                    status,
                                    durationMs
                            );

                        } else {

                            MDC.put(
                                    "errorCategory",
                                    "TRANSACTION_" + status
                            );

                            logger.error(
                                    "Transaction did not complete successfully. " +
                                            "operation={}, outcome={}, durationMs={}",
                                    operation,
                                    status,
                                    durationMs
                            );
                        }
                    }

                    return transaction;

                } catch (RuntimeException exception) {

                    long durationMs =
                            (System.nanoTime() - startTime) / 1_000_000;

                    MDC.put("durationMs", String.valueOf(durationMs));
                    MDC.put("outcome", "FAILED");
                    MDC.put(
                            "errorCategory",
                            exception.getClass().getSimpleName()
                    );

                    logger.error(
                            "Transaction execution failed. " +
                                    "operation={}, durationMs={}, errorCategory={}",
                            operation,
                            durationMs,
                            exception.getClass().getSimpleName(),
                            exception
                    );

                    throw exception;

                } finally {

                    // Prevent MDC leakage between executor tasks.
                    MDC.clear();

                    // Restore the worker's original context.
                    if (previousContext != null) {
                        MDC.setContextMap(previousContext);
                    }
                }

            }, executor);

        } catch (RejectedExecutionException exception) {

            // Submission rejection occurs on the submitting thread,
            // not inside the executor worker.
            Map<String, String> previousContext =
                    MDC.getCopyOfContextMap();

            try {
                MDC.put("operation", operation);
                MDC.put("accountRef", accountRef);
                MDC.put("outcome", "REJECTED");
                MDC.put("errorCategory", "EXECUTOR_REJECTED");

                // The task was rejected before execution began.
                MDC.put("durationMs", "0");

                logger.warn(
                        "Transaction submission rejected by executor. " +
                                "operation={}, accountRef={}, errorCategory={}, durationMs={}",
                        operation,
                        accountRef,
                        "EXECUTOR_REJECTED",
                        0
                );

            } finally {
                MDC.clear();

                if (previousContext != null) {
                    MDC.setContextMap(previousContext);
                }
            }

            return CompletableFuture.failedFuture(exception);
        }
    }

    @FunctionalInterface
    private interface TransactionTask {
        Transaction execute();
    }
}