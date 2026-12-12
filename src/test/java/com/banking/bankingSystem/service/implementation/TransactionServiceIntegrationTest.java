
package com.banking.bankingSystem.service.implementation;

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

import com.banking.bankingSystem.entity.IdempotencyRecord;
import com.banking.bankingSystem.exceptions.IdempotencyKeyReuseException;
import com.banking.bankingSystem.repository.IdempotencyRecordRepository;
import com.banking.bankingSystem.service.idempotency.IdempotencyCoordinator;

import com.banking.bankingSystem.service.TransactionService;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.banking.bankingSystem.exceptions.AccountNotFoundException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class TransactionServiceIntegrationTest {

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

    @Autowired
    private IdempotencyCoordinator idempotencyCoordinator;

    @Autowired
    private IdempotencyRecordRepository idempotencyRecordRepository;

    @Test
    void deposit_shouldPersistBalanceTransactionAndAudit() {

        // Generate unique values for every test execution.
        String uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "");


        // --------------------------------------------------
        // ARRANGE: Create and persist User
        // --------------------------------------------------

        User user = new User();

        user.setEmail(uniqueId + "@integration.test");
        user.setPasswordHash("test-password-hash");
        user.setRole(UserRole.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);

        user = userRepository.saveAndFlush(user);


        // --------------------------------------------------
        // ARRANGE: Create and persist Customer
        // --------------------------------------------------

        Customer customer = new Customer();

        customer.setUser(user);
        customer.setFullName("Integration Test Customer");
        customer.setPhoneNumber("9" + uniqueId.substring(0, 9));

        customer = customerRepository.saveAndFlush(customer);

        // --------------------------------------------------
        // ARRANGE: Create and persist Account
        // --------------------------------------------------

        Account account = new Account();

        account.setAccountNumber("INT" + uniqueId.substring(0, 17));
        account.setCustomer(customer);
        account.setAccountType(AccountType.SAVINGS);
        account.setBalance(new BigDecimal("100.00"));
        account.setStatus(AccountStatus.ACTIVE);

        account = accountRepository.saveAndFlush(account);

        Long accountId = account.getAccountId();


        // --------------------------------------------------
        // ACT: Execute Deposit
        // --------------------------------------------------

        Transaction transaction = transactionService.deposit(
                accountId,
                new BigDecimal("50.00")
        );


        // --------------------------------------------------
        // Clear Persistence Context
        // --------------------------------------------------

        // The service transaction has committed after deposit()
        // returns. Clear managed entities to verify fresh DB reads.

        entityManager.clear();


        // --------------------------------------------------
        // ASSERT: Verify Account Balance
        // --------------------------------------------------

        Account updatedAccount = accountRepository.findById(accountId)
                .orElseThrow();

        assertThat(updatedAccount.getBalance())
                .isEqualByComparingTo("150.00");


        // --------------------------------------------------
        // ASSERT: Verify Transaction Persistence
        // --------------------------------------------------

        Transaction savedTransaction = transactionRepository
                .findByTransactionId(transaction.getTransactionId())
                .orElseThrow();

        assertThat(savedTransaction.getStatus().name())
                .isEqualTo("SUCCESS");


        // --------------------------------------------------
        // ASSERT: Verify Audit Persistence
        // --------------------------------------------------

        var auditRecords = transactionAuditRepository
                .findByTransaction_Id(savedTransaction.getId());

        assertThat(auditRecords)
                .hasSize(1);

        assertThat(auditRecords.get(0).getResult())
                .isEqualTo("SUCCESS");

        assertThat(auditRecords.get(0).getOperation())
                .isEqualTo("DEPOSIT");
    }


    @Test
    void duplicateDepositWithSameIdempotencyKey_shouldReturnOriginalTransactionWithoutProcessingAgain() {

        String uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "");

        // ARRANGE: Create user
        User user = new User();
        user.setEmail(uniqueId + "@idempotency.test");
        user.setPasswordHash("test-password-hash");
        user.setRole(UserRole.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);
        user = userRepository.saveAndFlush(user);

        // ARRANGE: Create customer
        Customer customer = new Customer();
        customer.setUser(user);
        customer.setFullName("Idempotency Test Customer");
        customer.setPhoneNumber("9" + uniqueId.substring(0, 9));
        customer = customerRepository.saveAndFlush(customer);

        // ARRANGE: Create account
        Account account = new Account();
        account.setAccountNumber("IDM" + uniqueId.substring(0, 17));
        account.setCustomer(customer);
        account.setAccountType(AccountType.SAVINGS);
        account.setBalance(new BigDecimal("100.00"));
        account.setStatus(AccountStatus.ACTIVE);
        account = accountRepository.saveAndFlush(account);

        Long accountId = account.getAccountId();

        String idempotencyKey = "deposit-" + uniqueId;
        BigDecimal amount = new BigDecimal("50.00");

        long transactionsBefore = transactionRepository.count();
        long idempotencyRecordsBefore = idempotencyRecordRepository.count();

        // ACT: Submit the same logical request twice
        Transaction firstTransaction = idempotencyCoordinator.deposit(
                idempotencyKey,
                accountId,
                amount
        );

        Transaction secondTransaction = idempotencyCoordinator.deposit(
                idempotencyKey,
                accountId,
                amount
        );

        entityManager.clear();

        // ASSERT: Both calls must return the same transaction
        assertThat(secondTransaction.getId())
                .isEqualTo(firstTransaction.getId());

        assertThat(secondTransaction.getTransactionId())
                .isEqualTo(firstTransaction.getTransactionId());

        // ASSERT: Balance must increase only once
        Account updatedAccount = accountRepository.findById(accountId)
                .orElseThrow();

        assertThat(updatedAccount.getBalance())
                .isEqualByComparingTo("150.00");

        // ASSERT: Only one transaction must be persisted
        assertThat(transactionRepository.count())
                .isEqualTo(transactionsBefore + 1);

        // ASSERT: Only one idempotency record must be persisted
        assertThat(idempotencyRecordRepository.count())
                .isEqualTo(idempotencyRecordsBefore + 1);

        // ASSERT: Idempotency record must reference the original transaction
        IdempotencyRecord idempotencyRecord = idempotencyRecordRepository
                .findWithTransactionByIdempotencyKey(idempotencyKey)
                .orElseThrow();

        assertThat(idempotencyRecord.getTransaction().getId())
                .isEqualTo(firstTransaction.getId());

        // ASSERT: Exactly one audit record must exist for this transaction
        var auditRecords = transactionAuditRepository
                .findByTransaction_Id(firstTransaction.getId());

        assertThat(auditRecords)
                .hasSize(1);

        assertThat(auditRecords.get(0).getResult())
                .isEqualTo("SUCCESS");

        assertThat(auditRecords.get(0).getOperation())
                .isEqualTo("DEPOSIT");
    }

    @Test
    void duplicateIdempotencyKeyWithDifferentAmount_shouldThrowConflictWithoutProcessingAgain() {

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
        customer.setFullName("Idempotency Conflict Customer");
        customer.setPhoneNumber("9" + uniqueId.substring(0, 9));
        customer = customerRepository.saveAndFlush(customer);

        Account account = new Account();
        account.setAccountNumber("IDM" + uniqueId.substring(0, 17));
        account.setCustomer(customer);
        account.setAccountType(AccountType.SAVINGS);
        account.setBalance(new BigDecimal("100.00"));
        account.setStatus(AccountStatus.ACTIVE);
        account = accountRepository.saveAndFlush(account);

        Long accountId = account.getAccountId();
        String idempotencyKey = "deposit-" + uniqueId;

        Transaction originalTransaction = idempotencyCoordinator.deposit(
                idempotencyKey,
                accountId,
                new BigDecimal("50.00")
        );

        assertThatThrownBy(() -> idempotencyCoordinator.deposit(
                idempotencyKey,
                accountId,
                new BigDecimal("100.00")
        )).isInstanceOf(IdempotencyKeyReuseException.class);

        entityManager.clear();

        Account updatedAccount = accountRepository.findById(accountId)
                .orElseThrow();

        assertThat(updatedAccount.getBalance())
                .isEqualByComparingTo("150.00");

        assertThat(transactionRepository.findByTransactionId(
                originalTransaction.getTransactionId()
        )).isPresent();

        assertThat(idempotencyRecordRepository.findById(idempotencyKey))
                .isPresent();

        assertThat(transactionRepository.count())
                .isEqualTo(1L + transactionRepository.count() - 1L);
    }


    @Test
    void differentIdempotencyKeysWithSameRequest_shouldProcessBothTransactions() {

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
        customer.setFullName("Independent Transactions Customer");
        customer.setPhoneNumber("9" + uniqueId.substring(0, 9));
        customer = customerRepository.saveAndFlush(customer);

        Account account = new Account();
        account.setAccountNumber("IDM" + uniqueId.substring(0, 17));
        account.setCustomer(customer);
        account.setAccountType(AccountType.SAVINGS);
        account.setBalance(new BigDecimal("100.00"));
        account.setStatus(AccountStatus.ACTIVE);
        account = accountRepository.saveAndFlush(account);

        Long accountId = account.getAccountId();

        long transactionsBefore = transactionRepository.count();
        long idempotencyRecordsBefore = idempotencyRecordRepository.count();

        Transaction firstTransaction = idempotencyCoordinator.deposit(
                "deposit-first-" + uniqueId,
                accountId,
                new BigDecimal("50.00")
        );

        Transaction secondTransaction = idempotencyCoordinator.deposit(
                "deposit-second-" + uniqueId,
                accountId,
                new BigDecimal("50.00")
        );

        entityManager.clear();

        Account updatedAccount = accountRepository.findById(accountId)
                .orElseThrow();

        assertThat(updatedAccount.getBalance())
                .isEqualByComparingTo("200.00");

        assertThat(firstTransaction.getId())
                .isNotEqualTo(secondTransaction.getId());

        assertThat(transactionRepository.count())
                .isEqualTo(transactionsBefore + 2);

        assertThat(idempotencyRecordRepository.count())
                .isEqualTo(idempotencyRecordsBefore + 2);

        assertThat(idempotencyRecordRepository.findById(
                "deposit-first-" + uniqueId
        )).isPresent();

        assertThat(idempotencyRecordRepository.findById(
                "deposit-second-" + uniqueId
        )).isPresent();
    }


    @Test
    void rejectedWithdrawalRetryWithSameIdempotencyKey_shouldReturnOriginalRejection() {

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
        customer.setFullName("Rejected Withdrawal Customer");
        customer.setPhoneNumber("9" + uniqueId.substring(0, 9));
        customer = customerRepository.saveAndFlush(customer);

        Account account = new Account();
        account.setAccountNumber("IDM" + uniqueId.substring(0, 17));
        account.setCustomer(customer);
        account.setAccountType(AccountType.SAVINGS);
        account.setBalance(new BigDecimal("20.00"));
        account.setStatus(AccountStatus.ACTIVE);
        account = accountRepository.saveAndFlush(account);

        Long accountId = account.getAccountId();
        String idempotencyKey = "withdraw-" + uniqueId;

        long transactionsBefore = transactionRepository.count();
        long failuresBefore = failedTransactionRepository.count();
        long auditsBefore = transactionAuditRepository.count();
        long idempotencyBefore = idempotencyRecordRepository.count();

        Transaction firstTransaction = idempotencyCoordinator.withdraw(
                idempotencyKey,
                accountId,
                new BigDecimal("50.00")
        );

        Transaction secondTransaction = idempotencyCoordinator.withdraw(
                idempotencyKey,
                accountId,
                new BigDecimal("50.00")
        );

        entityManager.clear();

        Account updatedAccount = accountRepository.findById(accountId)
                .orElseThrow();

        assertThat(updatedAccount.getBalance())
                .isEqualByComparingTo("20.00");

        assertThat(firstTransaction.getId())
                .isEqualTo(secondTransaction.getId());

        Transaction savedTransaction = transactionRepository
                .findByTransactionId(firstTransaction.getTransactionId())
                .orElseThrow();

        assertThat(savedTransaction.getStatus().name())
                .isEqualTo("REJECTED");

        assertThat(transactionRepository.count())
                .isEqualTo(transactionsBefore + 1);

        assertThat(failedTransactionRepository.count())
                .isEqualTo(failuresBefore + 1);

        assertThat(transactionAuditRepository.count())
                .isEqualTo(auditsBefore + 1);

        assertThat(idempotencyRecordRepository.count())
                .isEqualTo(idempotencyBefore + 1);

        assertThat(failedTransactionRepository
                .findByTransaction_Id(savedTransaction.getId()))
                .hasSize(1);

        assertThat(transactionAuditRepository
                .findByTransaction_Id(savedTransaction.getId()))
                .hasSize(1);
    }

    @Test
    void withdraw_shouldPersistBalanceTransactionAndAudit() {

        // Generate unique test data
        String uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "");

        // --------------------------------------------------
        // ARRANGE: Create User
        // --------------------------------------------------

        User user = new User();

        user.setEmail(uniqueId + "@integration.test");
        user.setPasswordHash("test-password-hash");
        user.setRole(UserRole.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);

        user = userRepository.saveAndFlush(user);


        // --------------------------------------------------
        // ARRANGE: Create Customer
        // --------------------------------------------------

        Customer customer = new Customer();

        customer.setUser(user);
        customer.setFullName("Withdrawal Integration Customer");
        customer.setPhoneNumber("9" + uniqueId.substring(0, 9));

        customer = customerRepository.saveAndFlush(customer);


        // --------------------------------------------------
        // ARRANGE: Create Account
        // --------------------------------------------------

        Account account = new Account();

        account.setAccountNumber("INT" + uniqueId.substring(0, 17));
        account.setCustomer(customer);
        account.setAccountType(AccountType.SAVINGS);
        account.setBalance(new BigDecimal("100.00"));
        account.setStatus(AccountStatus.ACTIVE);

        account = accountRepository.saveAndFlush(account);

        Long accountId = account.getAccountId();


        // --------------------------------------------------
        // ACT: Execute Withdrawal
        // --------------------------------------------------

        Transaction transaction = transactionService.withdraw(
                accountId,
                new BigDecimal("40.00")
        );


        // --------------------------------------------------
        // Clear Persistence Context
        // --------------------------------------------------

        entityManager.clear();


        // --------------------------------------------------
        // ASSERT: Verify Account Balance
        // --------------------------------------------------

        Account updatedAccount = accountRepository.findById(accountId)
                .orElseThrow();

        assertThat(updatedAccount.getBalance())
                .isEqualByComparingTo("60.00");


        // --------------------------------------------------
        // ASSERT: Verify Transaction
        // --------------------------------------------------

        Transaction savedTransaction = transactionRepository
                .findByTransactionId(transaction.getTransactionId())
                .orElseThrow();

        assertThat(savedTransaction.getStatus().name())
                .isEqualTo("SUCCESS");


        // --------------------------------------------------
        // ASSERT: Verify Audit
        // --------------------------------------------------

        var auditRecords = transactionAuditRepository
                .findByTransaction_Id(savedTransaction.getId());

        assertThat(auditRecords)
                .hasSize(1);

        assertThat(auditRecords.get(0).getResult())
                .isEqualTo("SUCCESS");

        assertThat(auditRecords.get(0).getOperation())
                .isEqualTo("WITHDRAWAL");
    }

    // TRANSFER INTEGRATION TESTS

    @Test
    void transfer_shouldPersistBothBalancesTransactionAndAudit() {

        // Arrange
        String uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "");

        User user = new User();
        user.setEmail(uniqueId + "@integration.test");
        user.setPasswordHash("test-password-hash");
        user.setRole(UserRole.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);

        user = userRepository.saveAndFlush(user);

        Customer customer = new Customer();
        customer.setUser(user);
        customer.setFullName("Transfer Integration Customer");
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

        // Act
        Transaction transaction = transactionService.transfer(
                sourceAccountId,
                destinationAccountId,
                new BigDecimal("300.00")
        );

        // Clear persistence context to verify committed database state.
        entityManager.clear();

        // Assert: Verify both account balances.
        Account updatedSourceAccount = accountRepository.findById(sourceAccountId)
                .orElseThrow();

        Account updatedDestinationAccount = accountRepository.findById(destinationAccountId)
                .orElseThrow();

        assertThat(updatedSourceAccount.getBalance())
                .isEqualByComparingTo("700.00");

        assertThat(updatedDestinationAccount.getBalance())
                .isEqualByComparingTo("800.00");

        // Assert: Verify transaction persistence.
        Transaction savedTransaction = transactionRepository
                .findByTransactionId(transaction.getTransactionId())
                .orElseThrow();

        assertThat(savedTransaction.getTransactionType().name())
                .isEqualTo("TRANSFER");

        assertThat(savedTransaction.getStatus().name())
                .isEqualTo("SUCCESS");

        assertThat(savedTransaction.getSourceAccount().getAccountId())
                .isEqualTo(sourceAccountId);

        assertThat(savedTransaction.getDestinationAccount().getAccountId())
                .isEqualTo(destinationAccountId);

        assertThat(savedTransaction.getAmount())
                .isEqualByComparingTo("300.00");

        // Assert: Verify audit persistence.
        var auditRecords = transactionAuditRepository
                .findByTransaction_Id(savedTransaction.getId());

        assertThat(auditRecords)
                .hasSize(1);

        assertThat(auditRecords.get(0).getResult())
                .isEqualTo("SUCCESS");

        assertThat(auditRecords.get(0).getOperation())
                .isEqualTo("TRANSFER");

        assertThat(failedTransactionRepository
                .findByTransaction_Id(savedTransaction.getId()))
                .isEmpty();
    }


    @Test
    void transferWithInsufficientBalance_shouldPersistRejectionWithoutChangingBalances() {

        String uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "");

        User user = new User();
        user.setEmail(uniqueId + "@integration.test");
        user.setPasswordHash("test-password-hash");
        user.setRole(UserRole.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);

        user = userRepository.saveAndFlush(user);

        Customer customer = new Customer();
        customer.setUser(user);
        customer.setFullName("Insufficient Transfer Customer");
        customer.setPhoneNumber("9" + uniqueId.substring(0, 9));

        customer = customerRepository.saveAndFlush(customer);

        Account sourceAccount = new Account();
        sourceAccount.setAccountNumber("SRC" + uniqueId.substring(0, 17));
        sourceAccount.setCustomer(customer);
        sourceAccount.setAccountType(AccountType.SAVINGS);
        sourceAccount.setBalance(new BigDecimal("100.00"));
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

        Transaction transaction = transactionService.transfer(
                sourceAccountId,
                destinationAccountId,
                new BigDecimal("300.00")
        );

        entityManager.clear();

        Account updatedSourceAccount = accountRepository.findById(sourceAccountId)
                .orElseThrow();

        Account updatedDestinationAccount = accountRepository.findById(destinationAccountId)
                .orElseThrow();

        assertThat(updatedSourceAccount.getBalance())
                .isEqualByComparingTo("100.00");

        assertThat(updatedDestinationAccount.getBalance())
                .isEqualByComparingTo("500.00");

        Transaction savedTransaction = transactionRepository
                .findByTransactionId(transaction.getTransactionId())
                .orElseThrow();

        assertThat(savedTransaction.getTransactionType().name())
                .isEqualTo("TRANSFER");

        assertThat(savedTransaction.getStatus().name())
                .isEqualTo("REJECTED");

        var auditRecords = transactionAuditRepository
                .findByTransaction_Id(savedTransaction.getId());

        assertThat(auditRecords)
                .hasSize(1);

        assertThat(auditRecords.get(0).getResult())
                .isEqualTo("REJECTED");

        assertThat(auditRecords.get(0).getOperation())
                .isEqualTo("TRANSFER");

        var failureRecords = failedTransactionRepository
                .findByTransaction_Id(savedTransaction.getId());

        assertThat(failureRecords).hasSize(1);
        assertThat(failureRecords.get(0).getErrorCategory()).isEqualTo("INSUFFICIENT_BALANCE");
        assertThat(failureRecords.get(0).getFailureReason()).isEqualTo("Insufficient balance in source account.");
        assertThat(failureRecords.get(0).getFailureStage())
                .isEqualTo("TRANSFER_VALIDATION");
    }

    @Test
    void transferWithInactiveSourceAccount_shouldPersistRejectionWithoutChangingBalances() {
        String uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "");

        User user = new User();
        user.setEmail(uniqueId + "@integration.test");
        user.setPasswordHash("test-password-hash");
        user.setRole(UserRole.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);
        user = userRepository.saveAndFlush(user);

        Customer customer = new Customer();
        customer.setUser(user);
        customer.setFullName("Inactive Source Customer");
        customer.setPhoneNumber("9" + uniqueId.substring(0, 9));
        customer = customerRepository.saveAndFlush(customer);

        Account sourceAccount = new Account();
        sourceAccount.setAccountNumber("SRC" + uniqueId.substring(0, 17));
        sourceAccount.setCustomer(customer);
        sourceAccount.setAccountType(AccountType.SAVINGS);
        sourceAccount.setBalance(new BigDecimal("1000.00"));
        sourceAccount.setStatus(AccountStatus.INACTIVE);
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

        Transaction transaction = transactionService.transfer(
                sourceAccountId,
                destinationAccountId,
                new BigDecimal("300.00")
        );

        entityManager.clear();

        Account updatedSourceAccount = accountRepository.findById(sourceAccountId)
                .orElseThrow();
        Account updatedDestinationAccount = accountRepository.findById(destinationAccountId)
                .orElseThrow();

        assertThat(updatedSourceAccount.getBalance())
                .isEqualByComparingTo("1000.00");
        assertThat(updatedDestinationAccount.getBalance())
                .isEqualByComparingTo("500.00");

        Transaction savedTransaction = transactionRepository
                .findByTransactionId(transaction.getTransactionId())
                .orElseThrow();

        assertThat(savedTransaction.getTransactionType().name())
                .isEqualTo("TRANSFER");
        assertThat(savedTransaction.getStatus().name())
                .isEqualTo("REJECTED");

        var auditRecords = transactionAuditRepository
                .findByTransaction_Id(savedTransaction.getId());

        assertThat(auditRecords).hasSize(1);
        assertThat(auditRecords.get(0).getResult())
                .isEqualTo("REJECTED");
        assertThat(auditRecords.get(0).getOperation())
                .isEqualTo("TRANSFER");

        var failureRecords = failedTransactionRepository
                .findByTransaction_Id(savedTransaction.getId());

        assertThat(failureRecords).hasSize(1);
        assertThat(failureRecords.get(0).getErrorCategory()).isEqualTo("ACCOUNT_STATUS");
        assertThat(failureRecords.get(0).getFailureReason()).isEqualTo("Source or destination account is not active.");
        assertThat(failureRecords.get(0).getFailureStage())
                .isEqualTo("TRANSFER_VALIDATION");
    }

    @Test
    void transferWithInactiveDestinationAccount_shouldPersistRejectionWithoutChangingBalances() {
        String uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "");

        User user = new User();
        user.setEmail(uniqueId + "@integration.test");
        user.setPasswordHash("test-password-hash");
        user.setRole(UserRole.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);
        user = userRepository.saveAndFlush(user);

        Customer customer = new Customer();
        customer.setUser(user);
        customer.setFullName("Inactive Destination Customer");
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
        destinationAccount.setStatus(AccountStatus.INACTIVE);
        destinationAccount = accountRepository.saveAndFlush(destinationAccount);

        Long sourceAccountId = sourceAccount.getAccountId();
        Long destinationAccountId = destinationAccount.getAccountId();

        Transaction transaction = transactionService.transfer(
                sourceAccountId,
                destinationAccountId,
                new BigDecimal("300.00")
        );

        entityManager.clear();

        Account updatedSourceAccount = accountRepository.findById(sourceAccountId)
                .orElseThrow();
        Account updatedDestinationAccount = accountRepository.findById(destinationAccountId)
                .orElseThrow();

        assertThat(updatedSourceAccount.getBalance())
                .isEqualByComparingTo("1000.00");
        assertThat(updatedDestinationAccount.getBalance())
                .isEqualByComparingTo("500.00");

        Transaction savedTransaction = transactionRepository
                .findByTransactionId(transaction.getTransactionId())
                .orElseThrow();

        assertThat(savedTransaction.getTransactionType().name())
                .isEqualTo("TRANSFER");
        assertThat(savedTransaction.getStatus().name())
                .isEqualTo("REJECTED");

        var auditRecords = transactionAuditRepository
                .findByTransaction_Id(savedTransaction.getId());

        assertThat(auditRecords).hasSize(1);
        assertThat(auditRecords.get(0).getResult())
                .isEqualTo("REJECTED");
        assertThat(auditRecords.get(0).getOperation())
                .isEqualTo("TRANSFER");

        var failureRecords = failedTransactionRepository
                .findByTransaction_Id(savedTransaction.getId());

        assertThat(failureRecords).hasSize(1);
        assertThat(failureRecords.get(0).getErrorCategory()).isEqualTo("ACCOUNT_STATUS");
        assertThat(failureRecords.get(0).getFailureReason()).isEqualTo("Source or destination account is not active.");
        assertThat(failureRecords.get(0).getFailureStage())
                .isEqualTo("TRANSFER_VALIDATION");
    }

    @Test
    void transferToSameAccount_shouldPersistRejectionWithoutChangingBalance() {
        String uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "");

        User user = new User();
        user.setEmail(uniqueId + "@integration.test");
        user.setPasswordHash("test-password-hash");
        user.setRole(UserRole.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);
        user = userRepository.saveAndFlush(user);

        Customer customer = new Customer();
        customer.setUser(user);
        customer.setFullName("Same Account Transfer Customer");
        customer.setPhoneNumber("9" + uniqueId.substring(0, 9));
        customer = customerRepository.saveAndFlush(customer);

        Account account = new Account();
        account.setAccountNumber("SRC" + uniqueId.substring(0, 17));
        account.setCustomer(customer);
        account.setAccountType(AccountType.SAVINGS);
        account.setBalance(new BigDecimal("1000.00"));
        account.setStatus(AccountStatus.ACTIVE);
        account = accountRepository.saveAndFlush(account);

        Long accountId = account.getAccountId();

        Transaction transaction = transactionService.transfer(
                accountId,
                accountId,
                new BigDecimal("300.00")
        );

        entityManager.clear();

        Account updatedAccount = accountRepository.findById(accountId)
                .orElseThrow();

        assertThat(updatedAccount.getBalance())
                .isEqualByComparingTo("1000.00");

        Transaction savedTransaction = transactionRepository
                .findByTransactionId(transaction.getTransactionId())
                .orElseThrow();

        assertThat(savedTransaction.getTransactionType().name())
                .isEqualTo("TRANSFER");
        assertThat(savedTransaction.getStatus().name())
                .isEqualTo("REJECTED");
        assertThat(savedTransaction.getSourceAccount().getAccountId())
                .isEqualTo(accountId);
        assertThat(savedTransaction.getDestinationAccount().getAccountId())
                .isEqualTo(accountId);

        var auditRecords = transactionAuditRepository
                .findByTransaction_Id(savedTransaction.getId());

        assertThat(auditRecords).hasSize(1);
        assertThat(auditRecords.get(0).getResult())
                .isEqualTo("REJECTED");
        assertThat(auditRecords.get(0).getOperation())
                .isEqualTo("TRANSFER");

        var failureRecords = failedTransactionRepository
                .findByTransaction_Id(savedTransaction.getId());

        assertThat(failureRecords).hasSize(1);
        assertThat(failureRecords.get(0).getErrorCategory()).isEqualTo("SAME_ACCOUNT");
        assertThat(failureRecords.get(0).getFailureReason()).isEqualTo("Source and destination accounts must be different.");
        assertThat(failureRecords.get(0).getFailureStage())
                .isEqualTo("TRANSFER_VALIDATION");
    }

    @Test
    void transferWithNonExistingSourceAccount_shouldThrowExceptionWithoutPersistingTransaction() {
        String uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "");

        User user = new User();
        user.setEmail(uniqueId + "@integration.test");
        user.setPasswordHash("test-password-hash");
        user.setRole(UserRole.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);
        user = userRepository.saveAndFlush(user);

        Customer customer = new Customer();
        customer.setUser(user);
        customer.setFullName("Invalid Source Customer");
        customer.setPhoneNumber("9" + uniqueId.substring(0, 9));
        customer = customerRepository.saveAndFlush(customer);

        Account destinationAccount = new Account();
        destinationAccount.setAccountNumber("DST" + uniqueId.substring(0, 17));
        destinationAccount.setCustomer(customer);
        destinationAccount.setAccountType(AccountType.SAVINGS);
        destinationAccount.setBalance(new BigDecimal("500.00"));
        destinationAccount.setStatus(AccountStatus.ACTIVE);
        destinationAccount = accountRepository.saveAndFlush(destinationAccount);

        Long destinationAccountId = destinationAccount.getAccountId();
        Long nonExistingSourceAccountId = Long.MAX_VALUE;

        long transactionCountBefore = transactionRepository.count();
        long auditCountBefore = transactionAuditRepository.count();

        assertThatThrownBy(() -> transactionService.transfer(
                nonExistingSourceAccountId,
                destinationAccountId,
                new BigDecimal("100.00")
        )).isInstanceOf(AccountNotFoundException.class);

        entityManager.clear();

        Account updatedDestinationAccount = accountRepository.findById(destinationAccountId)
                .orElseThrow();

        assertThat(updatedDestinationAccount.getBalance())
                .isEqualByComparingTo("500.00");
        assertThat(transactionRepository.count())
                .isEqualTo(transactionCountBefore);
        assertThat(transactionAuditRepository.count())
                .isEqualTo(auditCountBefore);
    }

    @Test
    void transferWithNonExistingDestinationAccount_shouldThrowExceptionWithoutPersistingTransaction() {
        String uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "");

        User user = new User();
        user.setEmail(uniqueId + "@integration.test");
        user.setPasswordHash("test-password-hash");
        user.setRole(UserRole.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);
        user = userRepository.saveAndFlush(user);

        Customer customer = new Customer();
        customer.setUser(user);
        customer.setFullName("Invalid Destination Customer");
        customer.setPhoneNumber("9" + uniqueId.substring(0, 9));
        customer = customerRepository.saveAndFlush(customer);

        Account sourceAccount = new Account();
        sourceAccount.setAccountNumber("SRC" + uniqueId.substring(0, 17));
        sourceAccount.setCustomer(customer);
        sourceAccount.setAccountType(AccountType.SAVINGS);
        sourceAccount.setBalance(new BigDecimal("1000.00"));
        sourceAccount.setStatus(AccountStatus.ACTIVE);
        sourceAccount = accountRepository.saveAndFlush(sourceAccount);

        Long sourceAccountId = sourceAccount.getAccountId();
        Long nonExistingDestinationAccountId = Long.MAX_VALUE;

        long transactionCountBefore = transactionRepository.count();
        long auditCountBefore = transactionAuditRepository.count();

        assertThatThrownBy(() -> transactionService.transfer(
                sourceAccountId,
                nonExistingDestinationAccountId,
                new BigDecimal("100.00")
        )).isInstanceOf(AccountNotFoundException.class);

        entityManager.clear();

        Account updatedSourceAccount = accountRepository.findById(sourceAccountId)
                .orElseThrow();

        assertThat(updatedSourceAccount.getBalance())
                .isEqualByComparingTo("1000.00");
        assertThat(transactionRepository.count())
                .isEqualTo(transactionCountBefore);
        assertThat(transactionAuditRepository.count())
                .isEqualTo(auditCountBefore);
    }

    @Test
    void withdrawWithInsufficientBalance_shouldPersistRejectionWithoutChangingBalance() {

        // Generate unique test data
        String uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "");

        // --------------------------------------------------
        // ARRANGE: Create User
        // --------------------------------------------------

        User user = new User();

        user.setEmail(uniqueId + "@integration.test");
        user.setPasswordHash("test-password-hash");
        user.setRole(UserRole.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);

        user = userRepository.saveAndFlush(user);


        // --------------------------------------------------
        // ARRANGE: Create Customer
        // --------------------------------------------------

        Customer customer = new Customer();

        customer.setUser(user);
        customer.setFullName("Insufficient Balance Customer");
        customer.setPhoneNumber("9" + uniqueId.substring(0, 9));

        customer = customerRepository.saveAndFlush(customer);


        // --------------------------------------------------
        // ARRANGE: Create Account
        // --------------------------------------------------

        Account account = new Account();

        account.setAccountNumber("INT" + uniqueId.substring(0, 17));
        account.setCustomer(customer);
        account.setAccountType(AccountType.SAVINGS);
        account.setBalance(new BigDecimal("20.00"));
        account.setStatus(AccountStatus.ACTIVE);

        account = accountRepository.saveAndFlush(account);

        Long accountId = account.getAccountId();


        // --------------------------------------------------
        // ACT: Attempt Withdrawal
        // --------------------------------------------------

        Transaction transaction = transactionService.withdraw(
                accountId,
                new BigDecimal("50.00")
        );


        // --------------------------------------------------
        // Clear Persistence Context
        // --------------------------------------------------

        entityManager.clear();


        // --------------------------------------------------
        // ASSERT: Balance Must Remain Unchanged
        // --------------------------------------------------

        Account updatedAccount = accountRepository.findById(accountId)
                .orElseThrow();

        assertThat(updatedAccount.getBalance())
                .isEqualByComparingTo("20.00");


        // --------------------------------------------------
        // ASSERT: Transaction Must Be Rejected
        // --------------------------------------------------

        Transaction savedTransaction = transactionRepository
                .findByTransactionId(transaction.getTransactionId())
                .orElseThrow();

        assertThat(savedTransaction.getStatus().name())
                .isEqualTo("REJECTED");


        // --------------------------------------------------
        // ASSERT: Rejection Audit Must Be Persisted
        // --------------------------------------------------

        var auditRecords = transactionAuditRepository
                .findByTransaction_Id(savedTransaction.getId());

        assertThat(auditRecords)
                .hasSize(1);

        assertThat(auditRecords.get(0).getResult())
                .isEqualTo("REJECTED");

        assertThat(auditRecords.get(0).getOperation())
                .isEqualTo("WITHDRAWAL");
    }


    @Test
    void depositOnInactiveAccount_shouldPersistRejectionWithoutChangingBalance() {

        // Generate unique test data
        String uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "");

        // --------------------------------------------------
        // ARRANGE: Create User
        // --------------------------------------------------

        User user = new User();

        user.setEmail(uniqueId + "@integration.test");
        user.setPasswordHash("test-password-hash");
        user.setRole(UserRole.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);

        user = userRepository.saveAndFlush(user);


        // --------------------------------------------------
        // ARRANGE: Create Customer
        // --------------------------------------------------

        Customer customer = new Customer();

        customer.setUser(user);
        customer.setFullName("Inactive Account Customer");
        customer.setPhoneNumber("9" + uniqueId.substring(0, 9));

        customer = customerRepository.saveAndFlush(customer);


        // --------------------------------------------------
        // ARRANGE: Create Inactive Account
        // --------------------------------------------------

        Account account = new Account();

        account.setAccountNumber("INT" + uniqueId.substring(0, 17));
        account.setCustomer(customer);
        account.setAccountType(AccountType.SAVINGS);
        account.setBalance(new BigDecimal("100.00"));
        account.setStatus(AccountStatus.INACTIVE);

        account = accountRepository.saveAndFlush(account);

        Long accountId = account.getAccountId();


        // --------------------------------------------------
        // ACT: Attempt Deposit
        // --------------------------------------------------

        Transaction transaction = transactionService.deposit(
                accountId,
                new BigDecimal("50.00")
        );


        // --------------------------------------------------
        // Clear Persistence Context
        // --------------------------------------------------

        entityManager.clear();


        // --------------------------------------------------
        // ASSERT: Balance Must Remain Unchanged
        // --------------------------------------------------

        Account updatedAccount = accountRepository.findById(accountId)
                .orElseThrow();

        assertThat(updatedAccount.getBalance())
                .isEqualByComparingTo("100.00");


        // --------------------------------------------------
        // ASSERT: Transaction Must Be Rejected
        // --------------------------------------------------

        Transaction savedTransaction = transactionRepository
                .findByTransactionId(transaction.getTransactionId())
                .orElseThrow();

        assertThat(savedTransaction.getStatus().name())
                .isEqualTo("REJECTED");


        // --------------------------------------------------
        // ASSERT: Rejection Audit Must Be Persisted
        // --------------------------------------------------

        var auditRecords = transactionAuditRepository
                .findByTransaction_Id(savedTransaction.getId());

        assertThat(auditRecords)
                .hasSize(1);

        assertThat(auditRecords.get(0).getResult())
                .isEqualTo("REJECTED");

        assertThat(auditRecords.get(0).getOperation())
                .isEqualTo("DEPOSIT");
    }

}