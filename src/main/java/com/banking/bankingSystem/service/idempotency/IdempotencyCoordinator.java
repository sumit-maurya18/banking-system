package com.banking.bankingSystem.service.idempotency;

import com.banking.bankingSystem.entity.IdempotencyRecord;
import com.banking.bankingSystem.entity.Transaction;
import com.banking.bankingSystem.exceptions.IdempotencyKeyReuseException;
import com.banking.bankingSystem.repository.IdempotencyRecordRepository;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.dao.OptimisticLockingFailureException;

import java.math.BigDecimal;

@Service
public class IdempotencyCoordinator {

    private final IdempotencyRecordRepository idempotencyRecordRepository;
    private final IdempotencyKeyValidator keyValidator;
    private final RequestHashService requestHashService;
    private final IdempotentTransactionProcessor transactionProcessor;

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

        // First check: an earlier request may already have completed.
        IdempotencyRecord existingRecord = findExistingRecord(key);

        if (existingRecord != null) {
            return resolveExistingRecord(existingRecord, requestHash);
        }

        try {

            // The processor owns the database transaction.
            return operation.execute();

        } catch (DataIntegrityViolationException |
                 OptimisticLockingFailureException exception) {

            /*
             * The processor transaction has rolled back before control
             * reaches this catch block.
             *
             * A concurrent request may have committed the same key.
             * Retrieve that committed result using a fresh repository call.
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