package com.banking.bankingSystem.service.simulator;

import com.banking.bankingSystem.config.SimulatorProperties;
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

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class SimulatorFixtureService {

    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final SimulatorProperties simulatorProperties;

    public SimulatorFixtureService(
            UserRepository userRepository,
            CustomerRepository customerRepository,
            AccountRepository accountRepository,
            PasswordEncoder passwordEncoder,
            SimulatorProperties simulatorProperties) {

        this.userRepository = userRepository;
        this.customerRepository = customerRepository;
        this.accountRepository = accountRepository;
        this.passwordEncoder = passwordEncoder;
        this.simulatorProperties = simulatorProperties;
    }

    /**
     * Prepares simulator fixtures using application configuration.
     */
    @Transactional
    public List<Long> prepareFixtures() {

        return prepareFixtures(
                simulatorProperties.getFixtureAccountCount(),
                simulatorProperties.getInitialBalance()
        );
    }

    /**
     * Prepares simulator fixtures using run-specific configuration.
     */
    @Transactional
    public List<Long> prepareFixtures(
            int accountCount,
            BigDecimal initialBalance) {

        validateConfiguration(accountCount, initialBalance);

        List<Long> accountIds = new ArrayList<>(accountCount);

        // One random, undisclosed password hash for newly generated
        // simulator users. The simulator does not require login.
        String generatedPasswordHash =
                passwordEncoder.encode(UUID.randomUUID().toString());

        for (int i = 1; i <= accountCount; i++) {

            String sequence =
                    String.format(Locale.ROOT, "%06d", i);

            String email =
                    "simulator.customer." + sequence + "@banking.local";

            String phoneNumber =
                    "SIM" + String.format(
                            Locale.ROOT, "%012d", i
                    );

            String accountNumber =
                    "SIM" + String.format(
                            Locale.ROOT, "%017d", i
                    );

            User user = findOrCreateUser(
                    email,
                    generatedPasswordHash
            );

            Customer customer = findOrCreateCustomer(
                    user,
                    phoneNumber,
                    sequence
            );

            Account account = findOrCreateAccount(
                    customer,
                    accountNumber,
                    initialBalance
            );

            accountIds.add(account.getAccountId());
        }

        return List.copyOf(accountIds);
    }

    /**
     * Resets simulator fixtures using application configuration.
     */
    @Transactional
    public int resetFixtures() {

        return resetFixtures(
                simulatorProperties.getFixtureAccountCount(),
                simulatorProperties.getInitialBalance()
        );
    }

    /**
     * Resets simulator fixtures using run-specific configuration.
     */
    @Transactional
    public int resetFixtures(
            int accountCount,
            BigDecimal initialBalance) {

        validateConfiguration(accountCount, initialBalance);

        List<String> expectedAccountNumbers =
                new ArrayList<>(accountCount);

        Map<String, String> expectedOwners = new HashMap<>();

        for (int i = 1; i <= accountCount; i++) {

            String accountSequence =
                    String.format(Locale.ROOT, "%017d", i);

            String customerSequence =
                    String.format(Locale.ROOT, "%06d", i);

            String accountNumber = "SIM" + accountSequence;

            String expectedEmail =
                    "simulator.customer."
                            + customerSequence
                            + "@banking.local";

            expectedAccountNumbers.add(accountNumber);
            expectedOwners.put(accountNumber, expectedEmail);
        }

        List<Account> accounts =
                accountRepository.findByAccountNumberIn(
                        expectedAccountNumbers
                );

        if (accounts.size() != accountCount) {
            throw new IllegalStateException(
                    "Expected " + accountCount
                            + " simulator accounts but found "
                            + accounts.size()
                            + ". Run fixture preparation first."
            );
        }

        Map<String, Account> accountsByNumber = new HashMap<>();

        for (Account account : accounts) {

            Account previous = accountsByNumber.put(
                    account.getAccountNumber(),
                    account
            );

            if (previous != null) {
                throw new IllegalStateException(
                        "Duplicate simulator account found: "
                                + account.getAccountNumber()
                );
            }
        }

        // Phase 1: Validate every account. No balance changes here.
        for (String accountNumber : expectedAccountNumbers) {

            Account account = accountsByNumber.get(accountNumber);

            if (account == null) {
                throw new IllegalStateException(
                        "Missing simulator account: " + accountNumber
                );
            }

            if (account.getCustomer() == null
                    || account.getCustomer().getUser() == null) {

                throw new IllegalStateException(
                        "Simulator account has no valid owner: "
                                + accountNumber
                );
            }

            User owner = account.getCustomer().getUser();

            String expectedEmail = expectedOwners.get(accountNumber);

            if (!expectedEmail.equals(owner.getEmail())
                    || owner.getRole() != UserRole.CUSTOMER
                    || owner.getStatus() != UserStatus.ACTIVE) {

                throw new IllegalStateException(
                        "Simulator account ownership validation failed: "
                                + accountNumber
                );
            }

            if (account.getStatus() != AccountStatus.ACTIVE) {
                throw new IllegalStateException(
                        "Simulator account is not active: "
                                + accountNumber
                );
            }
        }

        // Phase 2: Reset balances only after all validations pass.
        for (String accountNumber : expectedAccountNumbers) {

            Account account = accountsByNumber.get(accountNumber);
            account.setBalance(initialBalance);
        }

        return accounts.size();
    }

    private User findOrCreateUser(
            String email,
            String passwordHash) {

        User user = userRepository.findByEmail(email).orElse(null);

        if (user == null) {

            user = new User();

            user.setEmail(email);
            user.setPasswordHash(passwordHash);
            user.setRole(UserRole.CUSTOMER);
            user.setStatus(UserStatus.ACTIVE);

            return userRepository.save(user);
        }

        if (user.getRole() != UserRole.CUSTOMER
                || user.getStatus() != UserStatus.ACTIVE) {

            throw new IllegalStateException(
                    "Existing simulator user is not an active customer: "
                            + email
            );
        }

        return user;
    }

    private Customer findOrCreateCustomer(
            User user,
            String phoneNumber,
            String sequence) {

        Customer customer = customerRepository
                .findByUser_UserId(user.getUserId())
                .orElse(null);

        if (customer != null) {
            return customer;
        }

        if (customerRepository.findByPhoneNumber(phoneNumber).isPresent()) {

            throw new IllegalStateException(
                    "Simulator phone number already belongs to another customer: "
                            + phoneNumber
            );
        }

        customer = new Customer();

        customer.setUser(user);
        customer.setFullName("Simulator Customer " + sequence);
        customer.setPhoneNumber(phoneNumber);

        return customerRepository.save(customer);
    }

    private Account findOrCreateAccount(
            Customer customer,
            String accountNumber,
            BigDecimal initialBalance) {

        Account account = accountRepository
                .findByAccountNumber(accountNumber)
                .orElse(null);

        if (account != null) {

            Long existingOwnerId =
                    account.getCustomer().getUser().getUserId();

            if (!existingOwnerId.equals(customer.getUser().getUserId())) {

                throw new IllegalStateException(
                        "Simulator account number belongs to another user: "
                                + accountNumber
                );
            }

            if (account.getStatus() != AccountStatus.ACTIVE) {

                throw new IllegalStateException(
                        "Existing simulator account is not active: "
                                + accountNumber
                );
            }

            return account;
        }

        account = new Account();

        account.setAccountNumber(accountNumber);
        account.setCustomer(customer);
        account.setAccountType(AccountType.SAVINGS);
        account.setBalance(initialBalance);
        account.setStatus(AccountStatus.ACTIVE);

        return accountRepository.save(account);
    }

    private void validateConfiguration(
            int accountCount,
            BigDecimal initialBalance) {

        if (accountCount <= 0) {
            throw new IllegalArgumentException(
                    "Simulator fixture account count must be positive."
            );
        }

        if (initialBalance == null
                || initialBalance.compareTo(BigDecimal.ZERO) <= 0) {

            throw new IllegalArgumentException(
                    "Simulator initial balance must be positive."
            );
        }

        if (initialBalance.stripTrailingZeros().scale() > 2
                || initialBalance.precision()
                - initialBalance.scale() > 17) {

            throw new IllegalArgumentException(
                    "Simulator initial balance exceeds account precision limits."
            );
        }
    }
}