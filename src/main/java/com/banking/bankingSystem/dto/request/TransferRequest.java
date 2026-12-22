
package com.banking.bankingSystem.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record TransferRequest(

        @NotNull(message = "Source account ID is required")
        @Positive(message = "Source account ID must be positive")
        Long sourceAccountId,

        @NotBlank(message = "Destination account number is required")
        @Size(max = 20, message = "Destination account number cannot exceed 20 characters")
        String destinationAccountNumber,

        @NotNull(message = "Amount is required")
        @Positive(message = "Amount must be greater than zero")
        BigDecimal amount

) {}