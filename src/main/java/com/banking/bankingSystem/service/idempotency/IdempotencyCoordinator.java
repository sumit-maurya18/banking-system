package com.banking.bankingSystem.service.idempotency;

import com.banking.bankingSystem.entity.IdempotencyRecord;
import com.banking.bankingSystem.entity.Transaction;
import com.banking.bankingSystem.exceptions.IdempotencyKeyReuseException;
import com.banking.bankingSystem.repository.IdempotencyRecordRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
public class IdempotencyCoordinator {

    private final IdempotencyRecordRepository idempotencyRecordRepository;
    private final IdempotencyKeyValidator keyValidator;
    private final RequestHashService requestHashService;
    private final IdempotentTransactionProcessor transactionProcessor;

    @Value("${banking.transaction.retry.max-attempts:3}")
    private int maxAttempts = 3;

    @Value("${banking.transaction.retry.delay-ms:25}")
    private long retryDelayMs = 25;

    public IdempotencyCoordinator(
            IdempotencyRecordRepository idempotencyRecordRepository,
            IdempotencyKeyValidator keyValidator,
            RequestHashService requestHashService,
            IdempotentTransactionProcessor transactionProcessor
    ) {
        this.idempotencyRecordRepository = idempotencyRecordRepository;
        this.keyValidator = keyValidator;
        this.requestHashService = requestHashService;
        this.transactionProcessor = transactionProcessor;
    }

    public Transaction deposit(
            String idempotencyKey,
            Long accountId,
            BigDecimal amount
    ) {
        String key = keyValidator.validate(idempotencyKey);
        String hash = requestHashService.hashDeposit(accountId, amount);

        return execute(key, hash, () ->
                transactionProcessor.processDeposit(
                        key, hash, accountId, amount
                )
        );
    }

    public Transaction withdraw(
            String idempotencyKey,
            Long accountId,
            BigDecimal amount
    ) {
        String key = keyValidator.validate(idempotencyKey);
        String hash = requestHashService.hashWithdrawal(accountId, amount);

        return execute(key, hash, () ->
                transactionProcessor.processWithdrawal(
                        key, hash, accountId, amount
                )
        );
    }

    public Transaction transfer(
            String idempotencyKey,
            Long sourceAccountId,
            Long destinationAccountId,
            BigDecimal amount
    ) {
        String key = keyValidator.validate(idempotencyKey);
        String hash = requestHashService.hashTransfer(
                sourceAccountId,
                destinationAccountId,
                amount
        );

        return execute(key, hash, () ->
                transactionProcessor.processTransfer(
                        key,
                        hash,
                        sourceAccountId,
                        destinationAccountId,
                        amount
                )
        );
    }

    private Transaction execute(
            String key,
            String requestHash,
            TransactionOperation operation
    ) {
        if (maxAttempts < 1) {
            throw new IllegalStateException(
                    "Optimistic lock retry max-attempts must be at least 1."
            );
        }

        if (retryDelayMs < 0) {
            throw new IllegalStateException(
                    "Optimistic lock retry delay-ms cannot be negative."
            );
        }

        // Return an already completed request without processing it again.
        IdempotencyRecord existingRecord = findExistingRecord(key);

        if (existingRecord != null) {
            return resolveExistingRecord(existingRecord, requestHash);
        }

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {

            try {
                // Each invocation starts a fresh transaction in the processor.
                return operation.execute();

            } catch (OptimisticLockingFailureException exception) {

                /*
                 * The failed processor transaction has rolled back.
                 * Check whether another request committed this idempotency key.
                 */
                IdempotencyRecord concurrentRecord = findExistingRecord(key);

                if (concurrentRecord != null) {
                    return resolveExistingRecord(
                            concurrentRecord,
                            requestHash
                    );
                }

                // No committed request exists. Retry only if attempts remain.
                if (attempt == maxAttempts) {
                    throw exception;
                }

                waitBeforeRetry(exception);

            } catch (DataIntegrityViolationException exception) {

                /*
                 * Preserve duplicate-idempotency-key handling.
                 * Unrelated integrity failures must propagate without retry.
                 */
                IdempotencyRecord concurrentRecord = findExistingRecord(key);

                if (concurrentRecord == null) {
                    throw exception;
                }

                return resolveExistingRecord(
                        concurrentRecord,
                        requestHash
                );
            }
        }

        throw new IllegalStateException(
                "Transaction processing exited unexpectedly."
        );
    }

    private void waitBeforeRetry(
            OptimisticLockingFailureException originalException
    ) {
        if (retryDelayMs == 0) {
            return;
        }

        try {
            Thread.sleep(retryDelayMs);
        } catch (InterruptedException interruptedException) {
            Thread.currentThread().interrupt();
            throw originalException;
        }
    }

    private IdempotencyRecord findExistingRecord(String key) {
        return idempotencyRecordRepository
                .findWithTransactionByIdempotencyKey(key)
                .orElse(null);
    }

    private Transaction resolveExistingRecord(
            IdempotencyRecord record,
            String requestHash
    ) {
        if (!record.getRequestHash().equals(requestHash)) {
            throw new IdempotencyKeyReuseException(
                    "This idempotency key has already been used "
                            + "with a different transaction request."
            );
        }

        return record.getTransaction();
    }

    @FunctionalInterface
    private interface TransactionOperation {
        Transaction execute();
    }
}