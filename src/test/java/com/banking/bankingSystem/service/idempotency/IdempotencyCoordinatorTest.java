package com.banking.bankingSystem.service.idempotency;

import com.banking.bankingSystem.entity.IdempotencyRecord;
import com.banking.bankingSystem.entity.Transaction;
import com.banking.bankingSystem.exceptions.IdempotencyKeyReuseException;
import com.banking.bankingSystem.repository.IdempotencyRecordRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.dao.OptimisticLockingFailureException;

import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.mockito.Mock;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class IdempotencyCoordinatorTest {

    @Mock
    private IdempotencyRecordRepository repository;

    @Mock
    private IdempotencyKeyValidator keyValidator;

    @Mock
    private RequestHashService requestHashService;

    @Mock
    private IdempotentTransactionProcessor transactionProcessor;

    @InjectMocks
    private IdempotencyCoordinator coordinator;

    private final String key = "deposit-key-123";
    private final String hash = "a".repeat(64);

    private Transaction transaction;

    @BeforeEach
    void setUp() {
        transaction = new Transaction();
        transaction.setTransactionId("TXN-123");
    }

    @Test
    void newRequest_shouldProcessAndReturnTransaction() {

        when(keyValidator.validate(key)).thenReturn(key);
        when(requestHashService.hashDeposit(
                1L, new BigDecimal("100.00")
        )).thenReturn(hash);

        when(repository.findWithTransactionByIdempotencyKey(key))
                .thenReturn(Optional.empty());

        when(transactionProcessor.processDeposit(
                key, hash, 1L, new BigDecimal("100.00")
        )).thenReturn(transaction);

        Transaction result = coordinator.deposit(
                key, 1L, new BigDecimal("100.00")
        );

        assertSame(transaction, result);

        verify(transactionProcessor).processDeposit(
                key, hash, 1L, new BigDecimal("100.00")
        );

        verify(repository, times(1))
                .findWithTransactionByIdempotencyKey(key);
    }

    @Test
    void existingKeyWithSameHash_shouldReturnOriginalTransaction() {

        IdempotencyRecord record =
                new IdempotencyRecord(key, hash, transaction);

        when(keyValidator.validate(key)).thenReturn(key);
        when(requestHashService.hashDeposit(
                1L, new BigDecimal("100.00")
        )).thenReturn(hash);

        when(repository.findWithTransactionByIdempotencyKey(key))
                .thenReturn(Optional.of(record));

        Transaction result = coordinator.deposit(
                key, 1L, new BigDecimal("100.00")
        );

        assertSame(transaction, result);

        verify(transactionProcessor, never())
                .processDeposit(anyString(), anyString(), anyLong(), any());

    }

    @Test
    void existingKeyWithDifferentHash_shouldThrowException() {

        String differentHash = "b".repeat(64);

        IdempotencyRecord record =
                new IdempotencyRecord(key, differentHash, transaction);

        when(keyValidator.validate(key)).thenReturn(key);
        when(requestHashService.hashDeposit(
                1L, new BigDecimal("100.00")
        )).thenReturn(hash);

        when(repository.findWithTransactionByIdempotencyKey(key))
                .thenReturn(Optional.of(record));

        assertThrows(
                IdempotencyKeyReuseException.class,
                () -> coordinator.deposit(
                        key, 1L, new BigDecimal("100.00")
                )
        );

        verify(transactionProcessor, never())
                .processDeposit(anyString(), anyString(), anyLong(), any());
    }

    @Test
    void concurrentDuplicate_shouldReturnCommittedTransaction() {

        IdempotencyRecord record =
                new IdempotencyRecord(key, hash, transaction);

        when(keyValidator.validate(key)).thenReturn(key);
        when(requestHashService.hashDeposit(
                1L, new BigDecimal("100.00")
        )).thenReturn(hash);

        when(repository.findWithTransactionByIdempotencyKey(key))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(record));

        when(transactionProcessor.processDeposit(
                key, hash, 1L, new BigDecimal("100.00")
        )).thenThrow(new DataIntegrityViolationException(
                "Duplicate idempotency key"
        ));

        Transaction result = coordinator.deposit(
                key, 1L, new BigDecimal("100.00")
        );

        assertSame(transaction, result);

        verify(repository, times(2))
                .findWithTransactionByIdempotencyKey(key);
    }

    @Test
    void optimisticLockConflictWithCommittedIdempotencyRecord_shouldReturnExistingTransaction() {

        IdempotencyRecord record =
                new IdempotencyRecord(key, hash, transaction);

        when(keyValidator.validate(key)).thenReturn(key);

        when(requestHashService.hashDeposit(
                1L, new BigDecimal("100.00")
        )).thenReturn(hash);

        when(repository.findWithTransactionByIdempotencyKey(key))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(record));

        when(transactionProcessor.processDeposit(
                key, hash, 1L, new BigDecimal("100.00")
        )).thenThrow(
                new OptimisticLockingFailureException(
                        "Concurrent account update"
                )
        );

        Transaction result = coordinator.deposit(
                key, 1L, new BigDecimal("100.00")
        );

        assertSame(transaction, result);

        verify(repository, times(2))
                .findWithTransactionByIdempotencyKey(key);
    }


    @Test
    void optimisticLockConflict_shouldRetryAndSucceedOnSecondAttempt() {

        OptimisticLockingFailureException lockException =
                new OptimisticLockingFailureException(
                        "Concurrent account update"
                );

        when(keyValidator.validate(key)).thenReturn(key);

        when(requestHashService.hashDeposit(
                1L, new BigDecimal("100.00")
        )).thenReturn(hash);

        when(repository.findWithTransactionByIdempotencyKey(key))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.empty());

        when(transactionProcessor.processDeposit(
                key, hash, 1L, new BigDecimal("100.00")
        )).thenThrow(lockException)
                .thenReturn(transaction);

        Transaction result = coordinator.deposit(
                key, 1L, new BigDecimal("100.00")
        );

        assertSame(transaction, result);

        verify(transactionProcessor, times(2)).processDeposit(
                key, hash, 1L, new BigDecimal("100.00")
        );

        verify(repository, times(2))
                .findWithTransactionByIdempotencyKey(key);
    }

    @Test
    void optimisticLockConflict_shouldPropagateAfterMaximumAttempts() {

        OptimisticLockingFailureException lockException =
                new OptimisticLockingFailureException(
                        "Concurrent account update"
                );

        when(keyValidator.validate(key)).thenReturn(key);

        when(requestHashService.hashDeposit(
                1L, new BigDecimal("100.00")
        )).thenReturn(hash);

        when(repository.findWithTransactionByIdempotencyKey(key))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.empty())
                .thenReturn(Optional.empty())
                .thenReturn(Optional.empty());

        when(transactionProcessor.processDeposit(
                key, hash, 1L, new BigDecimal("100.00")
        )).thenThrow(lockException)
                .thenThrow(lockException)
                .thenThrow(lockException);

        OptimisticLockingFailureException thrown = assertThrows(
                OptimisticLockingFailureException.class,
                () -> coordinator.deposit(
                        key, 1L, new BigDecimal("100.00")
                )
        );

        assertSame(lockException, thrown);

        verify(transactionProcessor, times(3)).processDeposit(
                key, hash, 1L, new BigDecimal("100.00")
        );

        verify(repository, times(4))
                .findWithTransactionByIdempotencyKey(key);
    }

    @Test
    void unrelatedDatabaseFailure_shouldBePropagated() {

        DataIntegrityViolationException databaseException =
                new DataIntegrityViolationException(
                        "Unrelated database constraint violation"
                );

        when(keyValidator.validate(key)).thenReturn(key);
        when(requestHashService.hashDeposit(
                1L, new BigDecimal("100.00")
        )).thenReturn(hash);

        when(repository.findWithTransactionByIdempotencyKey(key))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.empty());

        when(transactionProcessor.processDeposit(
                key, hash, 1L, new BigDecimal("100.00")
        )).thenThrow(databaseException);

        DataIntegrityViolationException thrown = assertThrows(
                DataIntegrityViolationException.class,
                () -> coordinator.deposit(
                        key, 1L, new BigDecimal("100.00")
                )
        );

        assertSame(databaseException, thrown);
    }

    @Test
    void concurrentDuplicateWithDifferentHash_shouldThrowReuseException() {

        String differentHash = "b".repeat(64);

        IdempotencyRecord record =
                new IdempotencyRecord(key, differentHash, transaction);

        when(keyValidator.validate(key)).thenReturn(key);
        when(requestHashService.hashDeposit(
                1L, new BigDecimal("100.00")
        )).thenReturn(hash);

        when(repository.findWithTransactionByIdempotencyKey(key))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(record));

        when(transactionProcessor.processDeposit(
                key, hash, 1L, new BigDecimal("100.00")
        )).thenThrow(new DataIntegrityViolationException(
                "Duplicate idempotency key"
        ));

        assertThrows(
                IdempotencyKeyReuseException.class,
                () -> coordinator.deposit(
                        key, 1L, new BigDecimal("100.00")
                )
        );
    }
}