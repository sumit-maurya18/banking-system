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

        CompletableFuture.allOf(firstRequest, secondRequest)
                .get(30, TimeUnit.SECONDS);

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