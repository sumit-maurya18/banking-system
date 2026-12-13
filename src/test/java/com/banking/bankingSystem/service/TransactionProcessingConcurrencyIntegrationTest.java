package com.banking.bankingSystem.service;

import com.banking.bankingSystem.entity.Account;
import com.banking.bankingSystem.entity.Customer;
import com.banking.bankingSystem.entity.Transaction;
import com.banking.bankingSystem.entity.User;

import com.banking.bankingSystem.enums.AccountStatus;
import com.banking.bankingSystem.enums.AccountType;
import com.banking.bankingSystem.enums.TransactionStatus;
import com.banking.bankingSystem.enums.UserRole;
import com.banking.bankingSystem.enums.UserStatus;

import com.banking.bankingSystem.repository.AccountRepository;
import com.banking.bankingSystem.repository.CustomerRepository;
import com.banking.bankingSystem.repository.TransactionAuditRepository;
import com.banking.bankingSystem.repository.TransactionRepository;
import com.banking.bankingSystem.repository.UserRepository;
import com.banking.bankingSystem.repository.IdempotencyRecordRepository;
import com.banking.bankingSystem.exceptions.IdempotencyKeyReuseException;

import jakarta.persistence.EntityManager;
import jakarta.persistence.OptimisticLockException;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class TransactionProcessingConcurrencyIntegrationTest {

    @Autowired
    private TransactionProcessingService transactionProcessingService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private TransactionAuditRepository transactionAuditRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private IdempotencyRecordRepository idempotencyRecordRepository;

    @Test
    void concurrentWithdrawals_shouldNeverAllowNegativeBalance()
            throws Exception {

        // --------------------------------------------------
        // ARRANGE: Create unique test data
        // --------------------------------------------------

        String uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "");

        User user = new User();
        user.setEmail(uniqueId + "@concurrency.test");
        user.setPasswordHash("test-password-hash");
        user.setRole(UserRole.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);

        user = userRepository.saveAndFlush(user);

        Customer customer = new Customer();
        customer.setUser(user);
        customer.setFullName("Withdrawal Concurrency Customer");
        customer.setPhoneNumber("9" + uniqueId.substring(0, 9));

        customer = customerRepository.saveAndFlush(customer);

        Account account = new Account();
        account.setAccountNumber("WDR" + uniqueId.substring(0, 17));
        account.setCustomer(customer);
        account.setAccountType(AccountType.SAVINGS);
        account.setBalance(new BigDecimal("10000.00"));
        account.setStatus(AccountStatus.ACTIVE);

        account = accountRepository.saveAndFlush(account);

        Long accountId = account.getAccountId();

        // --------------------------------------------------
        // ACT: Submit both withdrawals asynchronously
        // --------------------------------------------------

        CompletableFuture<Transaction> firstWithdrawal =
                transactionProcessingService.withdrawAsync(
                        "concurrency-withdrawal-7000" + uniqueId,
                        accountId,
                        new BigDecimal("7000.00")
                );

        CompletableFuture<Transaction> secondWithdrawal =
                transactionProcessingService.withdrawAsync(
                        "concurrency-withdrawal-5000" + uniqueId,
                        accountId,
                        new BigDecimal("5000.00")
                );

        // Wait for both futures to finish, even if one fails.
        CompletableFuture.allOf(
                firstWithdrawal.handle((result, exception) -> null),
                secondWithdrawal.handle((result, exception) -> null)
        ).get(30, TimeUnit.SECONDS);

        // --------------------------------------------------
        // ACT: Extract successful results
        // --------------------------------------------------

        Transaction firstResult =
                getSuccessfulResult(firstWithdrawal);

        Transaction secondResult =
                getSuccessfulResult(secondWithdrawal);

        boolean firstSucceeded =
                firstResult != null
                        && firstResult.getStatus() == TransactionStatus.SUCCESS;

        boolean secondSucceeded =
                secondResult != null
                        && secondResult.getStatus() == TransactionStatus.SUCCESS;

        // --------------------------------------------------
        // ASSERT: Verify committed database state
        // --------------------------------------------------

        entityManager.clear();

        Account updatedAccount = accountRepository.findById(accountId)
                .orElseThrow();

        // Balance must never become negative.
        assertThat(updatedAccount.getBalance())
                .isGreaterThanOrEqualTo(BigDecimal.ZERO);

        // Both withdrawals together exceed the opening balance.
        // Therefore, both must never succeed.
        assertThat(firstSucceeded && secondSucceeded)
                .isFalse();

        // At least one withdrawal must succeed.
        assertThat(firstSucceeded || secondSucceeded)
                .isTrue();

        // Verify the final balance.
        if (firstSucceeded) {
            assertThat(updatedAccount.getBalance())
                    .isEqualByComparingTo("3000.00");
        } else {
            assertThat(updatedAccount.getBalance())
                    .isEqualByComparingTo("5000.00");
        }

        // --------------------------------------------------
        // ASSERT: Verify successful transaction persistence
        // --------------------------------------------------

        List<Transaction> successfulTransactions =
                transactionRepository.findAll().stream()
                        .filter(transaction ->
                                transaction.getSourceAccount() != null
                                        && transaction.getSourceAccount()
                                        .getAccountId().equals(accountId)
                                        && transaction.getTransactionType()
                                        .name().equals("WITHDRAWAL")
                                        && transaction.getStatus()
                                        == TransactionStatus.SUCCESS)
                        .toList();

        assertThat(successfulTransactions)
                .hasSize(1);

        // --------------------------------------------------
        // ASSERT: Verify audit persistence
        // --------------------------------------------------

        Transaction successfulTransaction =
                successfulTransactions.get(0);

        assertThat(transactionAuditRepository
                .findByTransaction_Id(successfulTransaction.getId()))
                .isNotEmpty();
    }

    @Test
    void concurrentDeposits_shouldPreserveBalanceConsistency()
            throws Exception {

        // ARRANGE: Create unique test data.
        String uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "");

        User user = new User();
        user.setEmail(uniqueId + "@deposit-concurrency.test");
        user.setPasswordHash("test-password-hash");
        user.setRole(UserRole.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);
        user = userRepository.saveAndFlush(user);

        Customer customer = new Customer();
        customer.setUser(user);
        customer.setFullName("Deposit Concurrency Customer");
        customer.setPhoneNumber("7" + uniqueId.substring(0, 9));
        customer = customerRepository.saveAndFlush(customer);

        Account account = new Account();
        account.setAccountNumber("DEP" + uniqueId.substring(0, 17));
        account.setCustomer(customer);
        account.setAccountType(AccountType.SAVINGS);
        account.setBalance(new BigDecimal("1000.00"));
        account.setStatus(AccountStatus.ACTIVE);
        account = accountRepository.saveAndFlush(account);

        Long accountId = account.getAccountId();

        // ACT: Submit deposits with different idempotency keys.
        CompletableFuture<Transaction> firstDeposit =
                transactionProcessingService.depositAsync(
                        "concurrency-deposit-100-first-" + uniqueId,
                        accountId,
                        new BigDecimal("100.00")
                );

        CompletableFuture<Transaction> secondDeposit =
                transactionProcessingService.depositAsync(
                        "concurrency-deposit-100-second-" + uniqueId,
                        accountId,
                        new BigDecimal("100.00")
                );

        // Wait for both operations, including exceptional completion.
        CompletableFuture.allOf(
                firstDeposit.handle((result, exception) -> null),
                secondDeposit.handle((result, exception) -> null)
        ).get(30, TimeUnit.SECONDS);

        Transaction firstResult = getSuccessfulResult(firstDeposit);
        Transaction secondResult = getSuccessfulResult(secondDeposit);

        boolean firstSucceeded =
                firstResult != null
                        && firstResult.getStatus() == TransactionStatus.SUCCESS;

        boolean secondSucceeded =
                secondResult != null
                        && secondResult.getStatus() == TransactionStatus.SUCCESS;

        // ASSERT: Verify persisted account state.
        entityManager.clear();

        Account updatedAccount = accountRepository.findById(accountId)
                .orElseThrow();

        int successfulDepositCount =
                (firstSucceeded ? 1 : 0) + (secondSucceeded ? 1 : 0);

        BigDecimal expectedBalance = new BigDecimal("1000.00")
                .add(new BigDecimal("100.00")
                        .multiply(BigDecimal.valueOf(successfulDepositCount)));

        assertThat(updatedAccount.getBalance())
                .isEqualByComparingTo(expectedBalance);

        assertThat(successfulDepositCount)
                .isBetween(1, 2);

        // Verify successful transaction persistence.
        long successfulDepositCountInDatabase =
                transactionRepository.findAll().stream()
                        .filter(transaction ->
                                transaction.getDestinationAccount() != null
                                        && transaction.getDestinationAccount()
                                        .getAccountId().equals(accountId)
                                        && transaction.getTransactionType()
                                        .name().equals("DEPOSIT")
                                        && transaction.getStatus()
                                        == TransactionStatus.SUCCESS)
                        .count();

        assertThat(successfulDepositCountInDatabase)
                .isEqualTo(successfulDepositCount);
    }

    @Test
    void concurrentTransfersInSameDirection_shouldPreserveTotalBalance()
            throws Exception {

        String uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "");

        // Create customer.
        User user = new User();
        user.setEmail(uniqueId + "@transfer-concurrency.test");
        user.setPasswordHash("test-password-hash");
        user.setRole(UserRole.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);
        user = userRepository.saveAndFlush(user);

        Customer customer = new Customer();
        customer.setUser(user);
        customer.setFullName("Transfer Concurrency Customer");
        customer.setPhoneNumber("6" + uniqueId.substring(0, 9));
        customer = customerRepository.saveAndFlush(customer);

        // Source account: ₹10,000.
        Account source = new Account();
        source.setAccountNumber("SRC" + uniqueId.substring(0, 17));
        source.setCustomer(customer);
        source.setAccountType(AccountType.SAVINGS);
        source.setBalance(new BigDecimal("10000.00"));
        source.setStatus(AccountStatus.ACTIVE);
        source = accountRepository.saveAndFlush(source);

        // Destination account: ₹1,000.
        Account destination = new Account();
        destination.setAccountNumber("DST" + uniqueId.substring(0, 17));
        destination.setCustomer(customer);
        destination.setAccountType(AccountType.SAVINGS);
        destination.setBalance(new BigDecimal("1000.00"));
        destination.setStatus(AccountStatus.ACTIVE);
        destination = accountRepository.saveAndFlush(destination);

        Long sourceId = source.getAccountId();
        Long destinationId = destination.getAccountId();

        // Submit two transfers whose combined amount exceeds source balance.
        CompletableFuture<Transaction> firstTransfer =
                transactionProcessingService.transferAsync(
                        "transfer-7000-" + uniqueId,
                        sourceId,
                        destinationId,
                        new BigDecimal("7000.00")
                );

        CompletableFuture<Transaction> secondTransfer =
                transactionProcessingService.transferAsync(
                        "transfer-5000-" + uniqueId,
                        sourceId,
                        destinationId,
                        new BigDecimal("5000.00")
                );

        // Wait for both operations, including exceptional completion.
        CompletableFuture.allOf(
                firstTransfer.handle((result, exception) -> null),
                secondTransfer.handle((result, exception) -> null)
        ).get(30, TimeUnit.SECONDS);

        Transaction firstResult = getSuccessfulResult(firstTransfer);
        Transaction secondResult = getSuccessfulResult(secondTransfer);

        boolean firstSucceeded =
                firstResult != null
                        && firstResult.getStatus() == TransactionStatus.SUCCESS;

        boolean secondSucceeded =
                secondResult != null
                        && secondResult.getStatus() == TransactionStatus.SUCCESS;

        // Both transfers together exceed the source balance.
        assertThat(firstSucceeded && secondSucceeded).isFalse();

        assertThat(firstSucceeded || secondSucceeded).isTrue();

        // Read fresh committed database state.
        entityManager.clear();

        Account updatedSource = accountRepository.findById(sourceId)
                .orElseThrow();

        Account updatedDestination = accountRepository.findById(destinationId)
                .orElseThrow();

        // Neither account may become negative.
        assertThat(updatedSource.getBalance())
                .isGreaterThanOrEqualTo(BigDecimal.ZERO);

        assertThat(updatedDestination.getBalance())
                .isGreaterThanOrEqualTo(BigDecimal.ZERO);

        // Total money must remain conserved.
        BigDecimal finalTotal = updatedSource.getBalance()
                .add(updatedDestination.getBalance());

        assertThat(finalTotal).isEqualByComparingTo("11000.00");

        // Verify the source balance according to the successful transfer.
        if (firstSucceeded) {
            assertThat(updatedSource.getBalance())
                    .isEqualByComparingTo("3000.00");
            assertThat(updatedDestination.getBalance())
                    .isEqualByComparingTo("8000.00");
        } else {
            assertThat(updatedSource.getBalance())
                    .isEqualByComparingTo("5000.00");
            assertThat(updatedDestination.getBalance())
                    .isEqualByComparingTo("6000.00");
        }
    }


    @Test
    void concurrentOppositeDirectionTransfers_shouldPreserveTotalBalance()
            throws Exception {

        String uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "");

        // ARRANGE: Create customer.
        User user = new User();
        user.setEmail(uniqueId + "@opposite-transfer.test");
        user.setPasswordHash("test-password-hash");
        user.setRole(UserRole.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);
        user = userRepository.saveAndFlush(user);

        Customer customer = new Customer();
        customer.setUser(user);
        customer.setFullName("Opposite Transfer Customer");
        customer.setPhoneNumber("5" + uniqueId.substring(0, 9));
        customer = customerRepository.saveAndFlush(customer);

        // Create Account A.
        Account accountA = new Account();
        accountA.setAccountNumber("OPA" + uniqueId.substring(0, 17));
        accountA.setCustomer(customer);
        accountA.setAccountType(AccountType.SAVINGS);
        accountA.setBalance(new BigDecimal("10000.00"));
        accountA.setStatus(AccountStatus.ACTIVE);
        accountA = accountRepository.saveAndFlush(accountA);

        // Create Account B.
        Account accountB = new Account();
        accountB.setAccountNumber("OPB" + uniqueId.substring(0, 17));
        accountB.setCustomer(customer);
        accountB.setAccountType(AccountType.SAVINGS);
        accountB.setBalance(new BigDecimal("10000.00"));
        accountB.setStatus(AccountStatus.ACTIVE);
        accountB = accountRepository.saveAndFlush(accountB);

        Long accountAId = accountA.getAccountId();
        Long accountBId = accountB.getAccountId();

        // ACT: Submit transfers in opposite directions.
        CompletableFuture<Transaction> transferAToB =
                transactionProcessingService.transferAsync(
                        "opposite-a-to-b-" + uniqueId,
                        accountAId,
                        accountBId,
                        new BigDecimal("2000.00")
                );

        CompletableFuture<Transaction> transferBToA =
                transactionProcessingService.transferAsync(
                        "opposite-b-to-a-" + uniqueId,
                        accountBId,
                        accountAId,
                        new BigDecimal("3000.00")
                );

        // Wait for both operations, including exceptional completion.
        CompletableFuture.allOf(
                transferAToB.handle((result, exception) -> null),
                transferBToA.handle((result, exception) -> null)
        ).get(30, TimeUnit.SECONDS);

        Transaction firstResult = getSuccessfulResult(transferAToB);
        Transaction secondResult = getSuccessfulResult(transferBToA);

        boolean firstSucceeded =
                firstResult != null
                        && firstResult.getStatus() == TransactionStatus.SUCCESS;

        boolean secondSucceeded =
                secondResult != null
                        && secondResult.getStatus() == TransactionStatus.SUCCESS;

        // ASSERT: At least one transfer must succeed.
        assertThat(firstSucceeded || secondSucceeded).isTrue();

        // Read fresh committed account state.
        entityManager.clear();

        Account updatedA = accountRepository.findById(accountAId)
                .orElseThrow();

        Account updatedB = accountRepository.findById(accountBId)
                .orElseThrow();

        // Calculate expected balances from successful operations.
        BigDecimal expectedA = new BigDecimal("10000.00");

        BigDecimal expectedB = new BigDecimal("10000.00");

        if (firstSucceeded) {
            expectedA = expectedA.subtract(new BigDecimal("2000.00"));
            expectedB = expectedB.add(new BigDecimal("2000.00"));
        }

        if (secondSucceeded) {
            expectedB = expectedB.subtract(new BigDecimal("3000.00"));
            expectedA = expectedA.add(new BigDecimal("3000.00"));
        }

        // Verify both balances.
        assertThat(updatedA.getBalance())
                .isEqualByComparingTo(expectedA);

        assertThat(updatedB.getBalance())
                .isEqualByComparingTo(expectedB);

        // Neither account may become negative.
        assertThat(updatedA.getBalance())
                .isGreaterThanOrEqualTo(BigDecimal.ZERO);

        assertThat(updatedB.getBalance())
                .isGreaterThanOrEqualTo(BigDecimal.ZERO);

        // Total money must remain conserved.
        BigDecimal finalTotal = updatedA.getBalance()
                .add(updatedB.getBalance());

        assertThat(finalTotal)
                .isEqualByComparingTo("20000.00");

        // Verify audit records for successful transfers.
        if (firstSucceeded) {
            assertThat(transactionAuditRepository
                    .findByTransaction_Id(firstResult.getId()))
                    .isNotEmpty();
        }

        if (secondSucceeded) {
            assertThat(transactionAuditRepository
                    .findByTransaction_Id(secondResult.getId()))
                    .isNotEmpty();
        }
    }

    @Test
    void concurrentRequestsWithSameKeyAndDifferentPayloads_shouldRejectReuse()
            throws Exception {

        String uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "");

        // ARRANGE: Create customer and account.
        User user = new User();
        user.setEmail(uniqueId + "@idempotency-conflict.test");
        user.setPasswordHash("test-password-hash");
        user.setRole(UserRole.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);
        user = userRepository.saveAndFlush(user);

        Customer customer = new Customer();
        customer.setUser(user);
        customer.setFullName("Idempotency Conflict Customer");
        customer.setPhoneNumber("4" + uniqueId.substring(0, 9));
        customer = customerRepository.saveAndFlush(customer);

        Account account = new Account();
        account.setAccountNumber("IDC" + uniqueId.substring(0, 17));
        account.setCustomer(customer);
        account.setAccountType(AccountType.SAVINGS);
        account.setBalance(new BigDecimal("1000.00"));
        account.setStatus(AccountStatus.ACTIVE);
        account = accountRepository.saveAndFlush(account);

        Long accountId = account.getAccountId();

        String idempotencyKey = "same-key-different-payload-" + uniqueId;

        long transactionsBefore = transactionRepository.count();
        long idempotencyRecordsBefore = idempotencyRecordRepository.count();

        // ACT: Same key, different amounts.
        CompletableFuture<Transaction> firstRequest =
                transactionProcessingService.depositAsync(
                        idempotencyKey,
                        accountId,
                        new BigDecimal("100.00")
                );

        CompletableFuture<Transaction> secondRequest =
                transactionProcessingService.depositAsync(
                        idempotencyKey,
                        accountId,
                        new BigDecimal("200.00")
                );

        // Wait for both requests, including exceptional completion.
        CompletableFuture.allOf(
                firstRequest.handle((result, exception) -> null),
                secondRequest.handle((result, exception) -> null)
        ).get(30, TimeUnit.SECONDS);

        Transaction firstResult =
                getResultOrNullForKeyReuse(firstRequest);

        Transaction secondResult =
                getResultOrNullForKeyReuse(secondRequest);

        // ASSERT: Exactly one request must succeed.
        boolean firstSucceeded =
                firstResult != null
                        && firstResult.getStatus() == TransactionStatus.SUCCESS;

        boolean secondSucceeded =
                secondResult != null
                        && secondResult.getStatus() == TransactionStatus.SUCCESS;

        assertThat(firstSucceeded ^ secondSucceeded).isTrue();

        // Read committed database state.
        entityManager.clear();

        Account updatedAccount = accountRepository.findById(accountId)
                .orElseThrow();

        BigDecimal expectedBalance = firstSucceeded
                ? new BigDecimal("1100.00")
                : new BigDecimal("1200.00");

        assertThat(updatedAccount.getBalance())
                .isEqualByComparingTo(expectedBalance);

        // Exactly one transaction must be persisted.
        assertThat(transactionRepository.count())
                .isEqualTo(transactionsBefore + 1);

        // Exactly one idempotency record must be persisted.
        assertThat(idempotencyRecordRepository.count())
                .isEqualTo(idempotencyRecordsBefore + 1);

        // The losing request must specifically be rejected for key reuse.
        CompletableFuture<Transaction> losingRequest =
                firstSucceeded ? secondRequest : firstRequest;

        Throwable failure = getFailure(losingRequest);

        assertThat(failure)
                .isInstanceOf(IdempotencyKeyReuseException.class);
    }

    @Test
    void concurrentRequestsWithSameIdempotencyKey_shouldProcessOnlyOnce()
            throws Exception {

        // ARRANGE: Create unique test data.

        String uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "");

        User user = new User();
        user.setEmail(uniqueId + "@idempotency.test");
        user.setPasswordHash("test-password-hash");
        user.setRole(UserRole.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);

        user = userRepository.saveAndFlush(user);

        Customer customer = new Customer();
        customer.setUser(user);
        customer.setFullName("Idempotency Concurrency Customer");
        customer.setPhoneNumber("8" + uniqueId.substring(0, 9));

        customer = customerRepository.saveAndFlush(customer);

        Account account = new Account();
        account.setAccountNumber("IDM" + uniqueId.substring(0, 17));
        account.setCustomer(customer);
        account.setAccountType(AccountType.SAVINGS);
        account.setBalance(new BigDecimal("1000.00"));
        account.setStatus(AccountStatus.ACTIVE);

        account = accountRepository.saveAndFlush(account);

        Long accountId = account.getAccountId();

        String idempotencyKey = "concurrent-deposit-" + uniqueId;
        BigDecimal amount = new BigDecimal("100.00");

        long transactionsBefore = transactionRepository.count();
        long idempotencyRecordsBefore = idempotencyRecordRepository.count();

        // ACT: Submit two requests with the same key and payload.

        CompletableFuture<Transaction> firstRequest =
                transactionProcessingService.depositAsync(
                        idempotencyKey,
                        accountId,
                        amount
                );

        CompletableFuture<Transaction> secondRequest =
                transactionProcessingService.depositAsync(
                        idempotencyKey,
                        accountId,
                        amount
                );

        CompletableFuture.allOf(
                firstRequest.handle((result, exception) -> null),
                secondRequest.handle((result, exception) -> null)
        ).get(30, TimeUnit.SECONDS);

        Transaction firstResult = getSuccessfulResult(firstRequest);
        Transaction secondResult = getSuccessfulResult(secondRequest);

        // ASSERT: Both requests must return the same transaction.

        assertThat(firstResult).isNotNull();
        assertThat(secondResult).isNotNull();

        assertThat(firstResult.getId())
                .isEqualTo(secondResult.getId());

        assertThat(firstResult.getStatus())
                .isEqualTo(TransactionStatus.SUCCESS);

        // ASSERT: Verify committed database state.

        entityManager.clear();

        Account updatedAccount = accountRepository.findById(accountId)
                .orElseThrow();

        assertThat(updatedAccount.getBalance())
                .isEqualByComparingTo("1100.00");

        // Exactly one transaction must be created.

        assertThat(transactionRepository.count())
                .isEqualTo(transactionsBefore + 1);

        // Exactly one idempotency record must be created.

        assertThat(idempotencyRecordRepository.count())
                .isEqualTo(idempotencyRecordsBefore + 1);

        // Exactly one audit record must exist for the transaction.

        assertThat(transactionAuditRepository
                .findByTransaction_Id(firstResult.getId()))
                .hasSize(1);
    }

    // --------------------------------------------------
    // HELPER: Extract successful result or recognize
    // an optimistic-locking conflict
    // --------------------------------------------------

    private Throwable getFailure(CompletableFuture<Transaction> future)
            throws Exception {

        try {
            future.get(5, TimeUnit.SECONDS);
            return null;

        } catch (ExecutionException exception) {

            Throwable cause = exception.getCause();

            while (cause.getCause() != null
                    && (cause instanceof java.util.concurrent.CompletionException
                    || cause instanceof ExecutionException)) {
                cause = cause.getCause();
            }

            return cause;
        }
    }

    private Transaction getResultOrNullForKeyReuse(
            CompletableFuture<Transaction> future) {

        try {
            return future.get(5, TimeUnit.SECONDS);

        } catch (ExecutionException exception) {

            Throwable cause = exception.getCause();

            while (cause != null
                    && (cause instanceof ExecutionException
                    || cause instanceof java.util.concurrent.CompletionException)) {
                cause = cause.getCause();
            }

            if (cause instanceof IdempotencyKeyReuseException) {
                return null;
            }

            throw new AssertionError(
                    "Unexpected transaction processing failure.",
                    cause
            );

        } catch (TimeoutException exception) {

            throw new AssertionError("Transaction processing timed out.", exception);

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();
            throw new AssertionError("Test execution was interrupted.", exception);
        }
    }

    private Transaction getSuccessfulResult(
            CompletableFuture<Transaction> future) {

        try {
            return future.get(5, TimeUnit.SECONDS);

        } catch (ExecutionException exception) {

            Throwable cause = exception.getCause();

            if (cause instanceof OptimisticLockingFailureException
                    || cause instanceof OptimisticLockException) {
                return null;
            }

            throw new AssertionError(
                    "Unexpected transaction processing failure.",
                    cause
            );

        } catch (TimeoutException exception) {

            throw new AssertionError(
                    "Transaction processing timed out.",
                    exception
            );

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();

            throw new AssertionError(
                    "Test execution was interrupted.",
                    exception
            );
        }
    }
}