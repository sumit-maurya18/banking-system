package com.banking.bankingSystem.repository;

import com.banking.bankingSystem.entity.Account;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {

    Optional<Account> findByAccountNumber(String accountNumber);

    List<Account> findByCustomer_CustomerId(Long customerId);

    List<Account> findByCustomer_User_UserId(Long userId);

    List<Account> findByAccountNumberIn(List<String> accountNumbers);

}