package com.banking.bankingSystem.service;

import com.banking.bankingSystem.entity.Account;
import com.banking.bankingSystem.entity.Customer;
import com.banking.bankingSystem.entity.Transaction;
import com.banking.bankingSystem.entity.User;

import com.banking.bankingSystem.enums.AccountStatus;
import com.banking.bankingSystem.enums.AccountType;
import com.banking.bankingSystem.enums.UserRole;
import com.banking.bankingSystem.enums.UserStatus;

import com.banking.bankingSystem.repository.AccountRepository;
import com.banking.bankingSystem.repository.CustomerRepository;
import com.banking.bankingSystem.repository.FailedTransactionRepository;
import com.banking.bankingSystem.repository.TransactionAuditRepository;
import com.banking.bankingSystem.repository.TransactionRepository;
import com.banking.bankingSystem.repository.UserRepository;

import com.banking.bankingSystem.service.TransactionAuditService;
import com.banking.bankingSystem.service.TransactionService;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;

@SpringBootTest
class TransactionRollbackIntegrationTest {

    @Autowired
    private TransactionService transactionService;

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
    private FailedTransactionRepository failedTransactionRepository;

    @Autowired
    private EntityManager entityManager;

    @MockitoBean
    private TransactionAuditService transactionAuditService;

    @Test
    void rejectedTransfer_shouldRollbackTransactionAndFailureRecordWhenAuditRecordingFails() {

        String uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "");

        User user = new User();
        user.setEmail(uniqueId + "@rollback.test");
        user.setPasswordHash("test-password-hash");
        user.setRole(UserRole.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);

        user = userRepository.saveAndFlush(user);

        Customer customer = new Customer();
        customer.setUser(user);
        customer.setFullName("Rollback Test Customer");
        customer.setPhoneNumber("9" + uniqueId.substring(0, 9));

        customer = customerRepository.saveAndFlush(customer);

        Account sourceAccount = new Account();
        sourceAccount.setAccountNumber("SRC" + uniqueId.substring(0, 17));
        sourceAccount.setCustomer(customer);
        sourceAccount.setAccountType(AccountType.SAVINGS);
        sourceAccount.setBalance(new BigDecimal("1000.00"));
        sourceAccount.setStatus(AccountStatus.ACTIVE);

        sourceAccount = accountRepository.saveAndFlush(sourceAccount);

        Account destinationAccount = new Account();
        destinationAccount.setAccountNumber("DST" + uniqueId.substring(0, 17));
        destinationAccount.setCustomer(customer);
        destinationAccount.setAccountType(AccountType.SAVINGS);
        destinationAccount.setBalance(new BigDecimal("500.00"));
        destinationAccount.setStatus(AccountStatus.ACTIVE);

        destinationAccount = accountRepository.saveAndFlush(destinationAccount);

        Long sourceAccountId = sourceAccount.getAccountId();
        Long destinationAccountId = destinationAccount.getAccountId();

        long transactionCountBefore = transactionRepository.count();
        long failureCountBefore = failedTransactionRepository.count();
        long auditCountBefore = transactionAuditRepository.count();

        doThrow(new IllegalStateException("Simulated audit persistence failure"))
                .when(transactionAuditService)
                .recordAudit(
                        any(Transaction.class),
                        anyString(),
                        anyString(),
                        anyString(),
                        anyLong(),
                        anyString()
                );

        // Amount exceeds the source balance, so the service first creates
        // a REJECTED transaction and its FailedTransaction record.
        // The mocked audit failure must roll back both records.
        assertThatThrownBy(() -> transactionService.transfer(
                sourceAccountId,
                destinationAccountId,
                new BigDecimal("2000.00")
        )).isInstanceOf(IllegalStateException.class);

        entityManager.clear();

        Account updatedSourceAccount = accountRepository.findById(sourceAccountId)
                .orElseThrow();

        Account updatedDestinationAccount = accountRepository.findById(destinationAccountId)
                .orElseThrow();

        assertThat(updatedSourceAccount.getBalance())
                .isEqualByComparingTo("1000.00");

        assertThat(updatedDestinationAccount.getBalance())
                .isEqualByComparingTo("500.00");

        assertThat(transactionRepository.count())
                .isEqualTo(transactionCountBefore);

        assertThat(failedTransactionRepository.count())
                .isEqualTo(failureCountBefore);

        assertThat(transactionAuditRepository.count())
                .isEqualTo(auditCountBefore);
    }
}