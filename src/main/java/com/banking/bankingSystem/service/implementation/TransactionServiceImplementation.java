package com.banking.bankingSystem.service.implementation;

import com.banking.bankingSystem.entity.Account;
import com.banking.bankingSystem.entity.Transaction;

import com.banking.bankingSystem.enums.AccountStatus;
import com.banking.bankingSystem.enums.TransactionStatus;
import com.banking.bankingSystem.enums.TransactionType;

import com.banking.bankingSystem.repository.TransactionRepository;

import com.banking.bankingSystem.service.AccountService;
import com.banking.bankingSystem.service.TransactionService;
import com.banking.bankingSystem.service.TransactionAuditService;

import com.banking.bankingSystem.entity.FailedTransaction;
import com.banking.bankingSystem.repository.FailedTransactionRepository;
import com.banking.bankingSystem.repository.AccountRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.banking.bankingSystem.exceptions.InvalidTransactionAmountException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Service
public class TransactionServiceImplementation implements TransactionService {

    private static final BigDecimal MAX_TRANSACTION_AMOUNT =
            new BigDecimal("99999999999999999.99");

    private final AccountService accountService;
    private final TransactionRepository transactionRepository;
    private final TransactionAuditService transactionAuditService;
    private final FailedTransactionRepository failedTransactionRepository;
    private final AccountRepository accountRepository;

    public TransactionServiceImplementation(
            AccountService accountService,
            TransactionRepository transactionRepository,
            TransactionAuditService transactionAuditService,
            FailedTransactionRepository failedTransactionRepository,
            AccountRepository accountRepository
    ) {
        this.accountService = accountService;
        this.transactionRepository = transactionRepository;
        this.transactionAuditService = transactionAuditService;
        this.failedTransactionRepository = failedTransactionRepository;
        this.accountRepository = accountRepository;
    }

    // --------------------------------------------------
    // DEPOSIT
    // --------------------------------------------------

    @Override
    @Transactional
    public Transaction deposit(Long accountId, BigDecimal amount) {

        long startTime = System.nanoTime();

        // Step 1: Validate amount
        validateAmount(amount);

        // Step 2: Retrieve account
        Account account = accountService.getAccountById(accountId);

        // Step 3: Create transaction
        Transaction transaction = createTransaction(
                account,
                amount,
                TransactionType.DEPOSIT
        );

        // Step 4: Validate account status directly
        // Avoid throwing AccountNotActiveException across
        // another transactional service boundary.

        if (account.getStatus() != AccountStatus.ACTIVE) {

            transaction.setStatus(TransactionStatus.REJECTED);
            transaction.setCompletedAt(Instant.now());

            Transaction savedTransaction =
                    transactionRepository.save(transaction);

            recordAudit(
                    savedTransaction,
                    "TRANSACTION_REJECTED",
                    "DEPOSIT",
                    "REJECTED",
                    startTime,
                    "Account is not active."
            );

            return savedTransaction;
        }

        // Step 5: Update account balance
        BigDecimal updatedBalance = account.getBalance().add(amount);

        account.setBalance(updatedBalance);

        // Step 6: Mark transaction successful
        transaction.setStatus(TransactionStatus.SUCCESS);
        transaction.setCompletedAt(Instant.now());

        // Step 7: Persist transaction
        Transaction savedTransaction =
                transactionRepository.save(transaction);

        // Step 8: Record audit
        recordAudit(
                savedTransaction,
                "TRANSACTION_COMPLETED",
                "DEPOSIT",
                "SUCCESS",
                startTime,
                "Deposit completed successfully"
        );

        return savedTransaction;
    }

    // --------------------------------------------------
    // WITHDRAWAL
    // --------------------------------------------------

    @Override
    @Transactional
    public Transaction withdraw(Long accountId, BigDecimal amount) {

        long startTime = System.nanoTime();

        // Step 1: Validate amount
        validateAmount(amount);

        // Step 2: Retrieve account
        Account account = accountService.getAccountById(accountId);

        // Step 3: Create transaction
        Transaction transaction = createTransaction(
                account,
                amount,
                TransactionType.WITHDRAWAL
        );

        // Step 4: Validate account status directly

        if (account.getStatus() != AccountStatus.ACTIVE) {
            return rejectWithdrawal(
                    transaction,
                    startTime,
                    "ACCOUNT_STATUS",
                    "Account is not active."
            );
        }

        // Step 5: Check sufficient balance
        if (account.getBalance().compareTo(amount) < 0) {
            return rejectWithdrawal(
                    transaction,
                    startTime,
                    "INSUFFICIENT_BALANCE",
                    "Insufficient account balance"
            );
        }

        // Step 6: Update account balance
        BigDecimal updatedBalance = account.getBalance().subtract(amount);

        account.setBalance(updatedBalance);

        // Step 7: Mark transaction successful
        transaction.setStatus(TransactionStatus.SUCCESS);
        transaction.setCompletedAt(Instant.now());

        // Step 8: Persist transaction
        Transaction savedTransaction =
                transactionRepository.save(transaction);

        // Step 9: Record audit
        recordAudit(
                savedTransaction,
                "TRANSACTION_COMPLETED",
                "WITHDRAWAL",
                "SUCCESS",
                startTime,
                "Withdrawal completed successfully"
        );

        return savedTransaction;
    }


    // --------------------------------------------------
    // ACCOUNT-TO-ACCOUNT TRANSFER
    // --------------------------------------------------

    @Override
    @Transactional
    public Transaction transfer(
            Long sourceAccountId,
            Long destinationAccountId,
            BigDecimal amount
    ) {

        long startTime = System.nanoTime();

        // Step 1: Validate transaction amount
        validateAmount(amount);

        // Step 2: Retrieve both accounts
        Account sourceAccount =
                accountService.getAccountById(sourceAccountId);

        Account destinationAccount =
                accountService.getAccountById(destinationAccountId);

        // Step 3: Create transfer transaction
        Transaction transaction = createTransaction(
                sourceAccount,
                amount,
                TransactionType.TRANSFER
        );

        transaction.setDestinationAccount(destinationAccount);

        // Step 4: Reject transfer between the same account
        if (sourceAccountId.equals(destinationAccountId)) {

            return rejectTransfer(
                    transaction,
                    startTime,
                    "SAME_ACCOUNT",
                    "Source and destination accounts must be different."
            );
        }

        // Step 5: Validate both account statuses
        if (sourceAccount.getStatus() != AccountStatus.ACTIVE
                || destinationAccount.getStatus() != AccountStatus.ACTIVE) {

            return rejectTransfer(
                    transaction,
                    startTime,
                    "ACCOUNT_STATUS",
                    "Source or destination account is not active."
            );
        }

        // Step 6: Check sufficient source balance
        if (sourceAccount.getBalance().compareTo(amount) < 0) {

            return rejectTransfer(
                    transaction,
                    startTime,
                    "INSUFFICIENT_BALANCE",
                    "Insufficient balance in source account."
            );
        }

        // Step 7: Calculate updated balances
        BigDecimal updatedSourceBalance =
                sourceAccount.getBalance().subtract(amount);

        BigDecimal updatedDestinationBalance =
                destinationAccount.getBalance().add(amount);

        // Step 8: Validate destination balance precision limit
        if (updatedDestinationBalance.compareTo(MAX_TRANSACTION_AMOUNT) > 0) {

            return rejectTransfer(
                    transaction,
                    startTime,
                    "BALANCE_LIMIT",
                    "Destination account balance exceeds the supported limit."
            );
        }

        // Step 9: Update accounts in deterministic account ID order.
        // Both updates remain part of the same database transaction.

        if (sourceAccountId < destinationAccountId) {

            sourceAccount.setBalance(updatedSourceBalance);
            accountRepository.flush();

            destinationAccount.setBalance(updatedDestinationBalance);
            accountRepository.flush();

        } else {

            destinationAccount.setBalance(updatedDestinationBalance);
            accountRepository.flush();

            sourceAccount.setBalance(updatedSourceBalance);
            accountRepository.flush();
        }

        // Step 10: Mark transaction successful
        transaction.setStatus(TransactionStatus.SUCCESS);
        transaction.setCompletedAt(Instant.now());

        // Step 11: Persist transaction
        Transaction savedTransaction =
                transactionRepository.save(transaction);

        // Step 12: Record audit
        recordAudit(
                savedTransaction,
                "TRANSACTION_COMPLETED",
                "TRANSFER",
                "SUCCESS",
                startTime,
                "Account-to-account transfer completed successfully."
        );

        return savedTransaction;
    }


    private Transaction rejectWithdrawal(
            Transaction transaction,
            long startTime,
            String errorCategory,
            String reason
    ) {
        // Step 1: Mark transaction rejected
        transaction.setStatus(TransactionStatus.REJECTED);
        transaction.setCompletedAt(Instant.now());

        // Step 2: Persist main transaction
        Transaction savedTransaction =
                transactionRepository.save(transaction);

        // Step 3: Create failure record
        FailedTransaction failedTransaction = new FailedTransaction();

        failedTransaction.setTransaction(savedTransaction);
        failedTransaction.setErrorCategory(errorCategory);
        failedTransaction.setFailureReason(reason);
        failedTransaction.setFailureStage("WITHDRAWAL_VALIDATION");

        // Step 4: Persist failure record
        failedTransactionRepository.save(failedTransaction);

        // Step 5: Record audit event
        recordAudit(
                savedTransaction,
                "TRANSACTION_REJECTED",
                "WITHDRAWAL",
                "REJECTED",
                startTime,
                reason
        );

        return savedTransaction;
    }

    // --------------------------------------------------
    // TRANSFER REJECTION
    // --------------------------------------------------

    private Transaction rejectTransfer(
            Transaction transaction,
            long startTime,
            String errorCategory,
            String reason
    ) {

        // Step 1: Mark transaction as rejected
        transaction.setStatus(TransactionStatus.REJECTED);
        transaction.setCompletedAt(Instant.now());

        // Step 2: Persist main transaction record
        Transaction savedTransaction =
                transactionRepository.save(transaction);

        // Step 3: Create failure record
        FailedTransaction failedTransaction = new FailedTransaction();

        failedTransaction.setTransaction(savedTransaction);
        failedTransaction.setErrorCategory(errorCategory);
        failedTransaction.setFailureReason(reason);
        failedTransaction.setFailureStage("TRANSFER_VALIDATION");

        // Step 4: Persist failure record
        failedTransactionRepository.save(failedTransaction);

        // Step 5: Record audit event
        recordAudit(
                savedTransaction,
                "TRANSACTION_REJECTED",
                "TRANSFER",
                "REJECTED",
                startTime,
                reason
        );

        return savedTransaction;
    }

    // --------------------------------------------------
    // AMOUNT VALIDATION
    // --------------------------------------------------


    private void validateAmount(BigDecimal amount) {

        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {

            throw new InvalidTransactionAmountException(
                    "Transaction amount must be greater than zero."
            );
        }

        if (amount.stripTrailingZeros().scale() > 2) {

            throw new InvalidTransactionAmountException(
                    "Transaction amount cannot have more than two decimal places."
            );
        }

        if (amount.compareTo(MAX_TRANSACTION_AMOUNT) > 0) {

            throw new InvalidTransactionAmountException(
                    "Transaction amount exceeds the maximum supported limit of "
                            + MAX_TRANSACTION_AMOUNT.toPlainString()
            );
        }
    }


    // --------------------------------------------------
    // TRANSACTION CREATION
    // --------------------------------------------------

    private Transaction createTransaction(
            Account account,
            BigDecimal amount,
            TransactionType transactionType
    ) {

        Transaction transaction = new Transaction();

        transaction.setTransactionId(UUID.randomUUID().toString());
        transaction.setAmount(amount);
        transaction.setTransactionType(transactionType);
        transaction.setStatus(TransactionStatus.PENDING);

        if (transactionType == TransactionType.DEPOSIT) {

            transaction.setDestinationAccount(account);

        } else {

            transaction.setSourceAccount(account);
        }

        return transaction;
    }

    // --------------------------------------------------
    // AUDIT RECORDING
    // --------------------------------------------------

    private void recordAudit(
            Transaction transaction,
            String eventType,
            String operation,
            String result,
            long startTime,
            String message
    ) {

        long durationMs =
                (System.nanoTime() - startTime) / 1_000_000;

        transactionAuditService.recordAudit(
                transaction,
                eventType,
                operation,
                result,
                durationMs,
                message
        );
    }
}