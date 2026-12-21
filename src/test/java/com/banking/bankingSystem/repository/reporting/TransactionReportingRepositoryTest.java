
package com.banking.bankingSystem.repository.reporting;

import com.banking.bankingSystem.dto.reporting.*;
import com.banking.bankingSystem.entity.*;
import com.banking.bankingSystem.enums.*;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class TransactionReportingRepositoryTest {

    @Autowired
    private TransactionReportingRepository reportingRepository;

    @Autowired
    private EntityManager entityManager;

    private Customer createCustomer(String suffix) {
        User user = new User();
        user.setEmail("report-" + suffix + "@example.com");
        user.setPasswordHash("test-password-hash");
        user.setRole(UserRole.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);
        entityManager.persist(user);

        Customer customer = new Customer();
        customer.setUser(user);
        customer.setFullName("Reporting Test Customer");
        customer.setPhoneNumber(
                "9" + String.format(
                        "%09d",
                        Math.floorMod(
                                System.nanoTime(),
                                1_000_000_000L
                        )
                )
        );
        entityManager.persist(customer);

        return customer;
    }

    private Account createAccount(Customer customer, String suffix) {
        Account account = new Account();
        account.setAccountNumber("RPT" + suffix);
        account.setCustomer(customer);
        account.setAccountType(AccountType.SAVINGS);
        account.setBalance(new BigDecimal("10000.00"));
        account.setStatus(AccountStatus.ACTIVE);

        entityManager.persist(account);
        return account;
    }

    private Transaction createTransaction(
            Account source,
            Account destination,
            TransactionType type,
            TransactionStatus status,
            String amount
    ) {
        Transaction transaction = new Transaction();

        transaction.setTransactionId(
                "RPT-" + UUID.randomUUID()
        );
        transaction.setSourceAccount(source);
        transaction.setDestinationAccount(destination);
        transaction.setTransactionType(type);
        transaction.setAmount(new BigDecimal(amount));
        transaction.setStatus(status);

        entityManager.persist(transaction);
        return transaction;
    }

    @Test
    void shouldReturnTopAccountsByTransactionVolume() {
        String suffix = UUID.randomUUID().toString()
                .replace("-", "").substring(0, 12);

        Customer customer = createCustomer(suffix);
        Account source = createAccount(customer, suffix + "A");
        Account destination = createAccount(customer, suffix + "B");

        createTransaction(
                source,
                destination,
                TransactionType.TRANSFER,
                TransactionStatus.SUCCESS,
                "500.00"
        );

        entityManager.flush();
        entityManager.clear();

        List<TopAccountReport> results =
                reportingRepository.findTop10AccountsByTransactionVolume();

        assertNotNull(results);
        assertTrue(results.size() <= 10);

        assertTrue(results.stream().allMatch(
                result -> result.getTransactionCount() > 0
        ));

        assertTrue(results.stream().allMatch(
                result -> result.getTotalAmount()
                        .compareTo(BigDecimal.ZERO) >= 0
        ));
    }

    @Test
    void shouldGroupFailedTransactionsByReason() {
        String suffix = UUID.randomUUID().toString()
                .replace("-", "").substring(0, 12);

        Customer customer = createCustomer(suffix);
        Account account = createAccount(customer, suffix + "A");

        Transaction transaction = createTransaction(
                account,
                null,
                TransactionType.WITHDRAWAL,
                TransactionStatus.REJECTED,
                "20000.00"
        );

        entityManager.flush();

        FailedTransaction failure = new FailedTransaction();
        failure.setTransaction(transaction);
        failure.setErrorCategory("BUSINESS_VALIDATION");
        failure.setFailureReason("Reporting test failure");
        failure.setFailureStage("BALANCE_VALIDATION");

        entityManager.persist(failure);

        entityManager.flush();
        entityManager.clear();

        List<FailedTransactionReport> results =
                reportingRepository.findFailedTransactionsGroupedByReason();

        assertTrue(results.stream().anyMatch(
                result -> "Reporting test failure".equals(
                        result.getFailureReason()
                )
        ));
    }

    @Test
    void shouldReturnDailySuccessfulTransactionVolumeByType() {
        String suffix = UUID.randomUUID().toString()
                .replace("-", "").substring(0, 12);

        Customer customer = createCustomer(suffix);
        Account account = createAccount(customer, suffix + "A");

        createTransaction(
                null,
                account,
                TransactionType.DEPOSIT,
                TransactionStatus.SUCCESS,
                "1000.00"
        );

        entityManager.flush();

        Instant from = Instant.now().minusSeconds(86400);
        Instant to = Instant.now().plusSeconds(86400);

        entityManager.clear();

        List<DailyTransactionVolumeReport> results =
                reportingRepository.findDailyTransactionVolume(from, to);

        assertTrue(results.stream().anyMatch(
                result -> "DEPOSIT".equals(result.getTransactionType())
        ));
    }

    @Test
    void shouldReturnAccountsAboveTransactionThreshold() {
        String suffix = UUID.randomUUID().toString()
                .replace("-", "").substring(0, 12);

        Customer customer = createCustomer(suffix);
        Account account = createAccount(customer, suffix + "A");

        createTransaction(
                account,
                null,
                TransactionType.WITHDRAWAL,
                TransactionStatus.SUCCESS,
                "100.00"
        );

        createTransaction(
                account,
                null,
                TransactionType.WITHDRAWAL,
                TransactionStatus.SUCCESS,
                "200.00"
        );

        Long accountId = account.getAccountId();

        entityManager.flush();
        entityManager.clear();

        List<HighActivityAccountReport> results =
                reportingRepository.findAccountsAboveTransactionThreshold(1);

        assertTrue(results.stream().anyMatch(
                result -> result.getAccountId().equals(accountId)
        ));
    }

    @Test
    void shouldReturnPaginatedCustomerTransactionHistory() {
        String suffix = UUID.randomUUID().toString()
                .replace("-", "").substring(0, 12);

        Customer customer = createCustomer(suffix);

        Account source = createAccount(customer, suffix + "A");
        Account destination = createAccount(customer, suffix + "B");

        createTransaction(
                source,
                destination,
                TransactionType.TRANSFER,
                TransactionStatus.SUCCESS,
                "500.00"
        );

        createTransaction(
                source,
                destination,
                TransactionType.TRANSFER,
                TransactionStatus.SUCCESS,
                "100.00"
        );

        Long customerId = customer.getCustomerId();

        entityManager.flush();
        entityManager.clear();

        List<CustomerTransactionHistoryReport> results =
                reportingRepository.findCustomerTransactionHistory(
                        customerId,
                        PageRequest.of(0, 1)
                );

        assertEquals(1, results.size());
        assertNotNull(results.get(0).getTransactionId());
        assertEquals(
                "TRANSFER",
                results.get(0).getTransactionType()
        );
        assertNotNull(results.get(0).getSourceAccountNumber());
        assertNotNull(results.get(0).getDestinationAccountNumber());
    }
}