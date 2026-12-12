package com.banking.bankingSystem.service.idempotency;

import com.banking.bankingSystem.exceptions.InvalidIdempotencyKeyException;
import org.springframework.stereotype.Component;

@Component
public class IdempotencyKeyValidator {

    private static final int MAX_KEY_LENGTH = 100;

    public String validate(String idempotencyKey) {

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new InvalidIdempotencyKeyException(
                    "Idempotency key must not be null or blank."
            );
        }

        if (idempotencyKey.length() > MAX_KEY_LENGTH) {
            throw new InvalidIdempotencyKeyException(
                    "Idempotency key must not exceed 100 characters."
            );
        }

        if (!idempotencyKey.equals(idempotencyKey.trim())) {
            throw new InvalidIdempotencyKeyException(
                    "Idempotency key must not contain leading or trailing whitespace."
            );
        }

        return idempotencyKey;
    }
}
