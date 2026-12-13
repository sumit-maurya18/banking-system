package com.banking.bankingSystem.service;

import com.banking.bankingSystem.entity.Account;
import com.banking.bankingSystem.entity.Customer;
import com.banking.bankingSystem.entity.User;

import com.banking.bankingSystem.enums.AccountStatus;
import com.banking.bankingSystem.enums.AccountType;
import com.banking.bankingSystem.enums.UserRole;
import com.banking.bankingSystem.enums.UserStatus;

import com.banking.bankingSystem.repository.AccountRepository;
import com.banking.bankingSystem.repository.CustomerRepository;
import com.banking.bankingSystem.repository.UserRepository;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class AccountConcurrencyIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void concurrentUpdates_shouldPreventLostUpdatesUsingOptimisticLocking()
            throws Exception {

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
        customer.setFullName("Concurrency Test Customer");
        customer.setPhoneNumber("9" + uniqueId.substring(0, 9));

        customer = customerRepository.saveAndFlush(customer);

        Account account = new Account();
        account.setAccountNumber("CON" + uniqueId.substring(0, 17));
        account.setCustomer(customer);
        account.setAccountType(AccountType.SAVINGS);
        account.setBalance(new BigDecimal("1000.00"));
        account.setStatus(AccountStatus.ACTIVE);

        account = accountRepository.saveAndFlush(account);

        Long accountId = account.getAccountId();

        Long initialVersion = account.getVersion();

        CountDownLatch accountsLoaded = new CountDownLatch(2);
        CountDownLatch allowUpdates = new CountDownLatch(1);

        AtomicInteger successfulUpdates = new AtomicInteger();
        AtomicInteger optimisticLockFailures = new AtomicInteger();

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<?> firstTransaction = executor.submit(() ->
                    performConcurrentUpdate(
                            accountId,
                            accountsLoaded,
                            allowUpdates,
                            successfulUpdates,
                            optimisticLockFailures
                    )
            );

            Future<?> secondTransaction = executor.submit(() ->
                    performConcurrentUpdate(
                            accountId,
                            accountsLoaded,
                            allowUpdates,
                            successfulUpdates,
                            optimisticLockFailures
                    )
            );

            assertThat(accountsLoaded.await(10, TimeUnit.SECONDS))
                    .isTrue();

            allowUpdates.countDown();

            firstTransaction.get(20, TimeUnit.SECONDS);
            secondTransaction.get(20, TimeUnit.SECONDS);

        } finally {
            allowUpdates.countDown();
            executor.shutdownNow();
        }

        Account updatedAccount = accountRepository.findById(accountId)
                .orElseThrow();

        assertThat(successfulUpdates.get()).isEqualTo(1);

        assertThat(optimisticLockFailures.get()).isEqualTo(1);

        assertThat(updatedAccount.getBalance())
                .isEqualByComparingTo("1100.00");

        assertThat(updatedAccount.getVersion())
                .isEqualTo(initialVersion + 1);
    }

    private void performConcurrentUpdate(
            Long accountId,
            CountDownLatch accountsLoaded,
            CountDownLatch allowUpdates,
            AtomicInteger successfulUpdates,
            AtomicInteger optimisticLockFailures
    ) {

        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        try {
            transactionTemplate.execute(status -> {

                Account account = accountRepository.findById(accountId)
                        .orElseThrow();

                accountsLoaded.countDown();

                try {
                    if (!allowUpdates.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException(
                                "Timed out waiting for concurrent transactions."
                        );
                    }
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(
                            "Concurrent update interrupted.", exception
                    );
                }

                account.setBalance(
                        account.getBalance().add(new BigDecimal("100.00"))
                );

                accountRepository.saveAndFlush(account);

                return null;
            });

            successfulUpdates.incrementAndGet();

        } catch (OptimisticLockingFailureException exception) {
            optimisticLockFailures.incrementAndGet();
        }
    }
}