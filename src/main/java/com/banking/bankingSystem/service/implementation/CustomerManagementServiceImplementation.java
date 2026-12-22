package com.banking.bankingSystem.service.implementation;

import com.banking.bankingSystem.dto.request.CreateCustomerRequest;
import com.banking.bankingSystem.dto.response.CreatedCustomerResponse;
import com.banking.bankingSystem.entity.Account;
import com.banking.bankingSystem.entity.Customer;
import com.banking.bankingSystem.entity.User;
import com.banking.bankingSystem.enums.AccountStatus;
import com.banking.bankingSystem.enums.UserRole;
import com.banking.bankingSystem.enums.UserStatus;
import com.banking.bankingSystem.repository.AccountRepository;
import com.banking.bankingSystem.repository.CustomerRepository;
import com.banking.bankingSystem.repository.UserRepository;
import com.banking.bankingSystem.service.CustomerManagementService;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;

@Service
public class CustomerManagementServiceImplementation
        implements CustomerManagementService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int MAX_ACCOUNT_NUMBER_ATTEMPTS = 10;

    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;

    public CustomerManagementServiceImplementation(
            UserRepository userRepository,
            CustomerRepository customerRepository,
            AccountRepository accountRepository,
            PasswordEncoder passwordEncoder) {

        this.userRepository = userRepository;
        this.customerRepository = customerRepository;
        this.accountRepository = accountRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public CreatedCustomerResponse createCustomer(
            CreateCustomerRequest request) {

        String email = request.email().trim().toLowerCase();
        String phoneNumber = request.phoneNumber().trim();

        if (userRepository.findByEmail(email).isPresent()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "An account with this email already exists."
            );
        }

        if (customerRepository.findByPhoneNumber(phoneNumber).isPresent()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A customer with this phone number already exists."
            );
        }

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(UserRole.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);

        user = userRepository.save(user);

        Customer customer = new Customer();
        customer.setUser(user);
        customer.setFullName(request.fullName().trim());
        customer.setPhoneNumber(phoneNumber);

        customer = customerRepository.save(customer);

        Account account = new Account();
        account.setAccountNumber(generateAccountNumber());
        account.setCustomer(customer);
        account.setAccountType(request.accountType());
        account.setBalance(request.initialBalance());
        account.setStatus(AccountStatus.ACTIVE);

        account = accountRepository.save(account);

        return new CreatedCustomerResponse(
                user.getUserId(),
                customer.getCustomerId(),
                account.getAccountId(),
                customer.getFullName(),
                user.getEmail(),
                customer.getPhoneNumber(),
                account.getAccountNumber(),
                account.getAccountType(),
                account.getBalance(),
                account.getStatus().name()
        );
    }

    private String generateAccountNumber() {

        for (int attempt = 0;
             attempt < MAX_ACCOUNT_NUMBER_ATTEMPTS;
             attempt++) {

            StringBuilder number = new StringBuilder(16);

            number.append(RANDOM.nextInt(9) + 1);

            for (int i = 1; i < 16; i++) {
                number.append(RANDOM.nextInt(10));
            }

            String accountNumber = number.toString();

            if (accountRepository.findByAccountNumber(accountNumber)
                    .isEmpty()) {
                return accountNumber;
            }
        }

        throw new IllegalStateException(
                "Unable to generate a unique account number."
        );
    }
}