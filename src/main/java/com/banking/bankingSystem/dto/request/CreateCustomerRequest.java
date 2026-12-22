package com.banking.bankingSystem.dto.request;

import com.banking.bankingSystem.enums.AccountType;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record CreateCustomerRequest(

        @NotBlank(message = "Customer name is required")
        @Size(max = 100, message = "Customer name cannot exceed 100 characters")
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "Enter a valid email address")
        @Size(max = 150, message = "Email cannot exceed 150 characters")
        String email,

        @NotBlank(message = "Phone number is required")
        @Size(max = 15, message = "Phone number cannot exceed 15 characters")
        @Pattern(
                regexp = "^[0-9+() -]{7,15}$",
                message = "Enter a valid phone number"
        )
        String phoneNumber,

        @NotNull(message = "Account type is required")
        AccountType accountType,

        @NotNull(message = "Opening balance is required")
        @DecimalMin(value = "0.00", message = "Opening balance cannot be negative")
        @Digits(
                integer = 17,
                fraction = 2,
                message = "Opening balance can have at most 2 decimal places"
        )
        BigDecimal initialBalance,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 72, message = "Password must contain 8 to 72 characters")
        String password

) {}