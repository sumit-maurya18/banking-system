package com.banking.bankingSystem.service.simulator;

import com.banking.bankingSystem.enums.TransactionType;
import com.banking.bankingSystem.service.simulator.model.SimulatedTransactionRequest;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;

@Component
public class TransactionWorkloadGenerator {

    private static final BigDecimal MIN_AMOUNT =
            new BigDecimal("100.00");

    private static final BigDecimal MAX_AMOUNT =
            new BigDecimal("10000.00");

    public List<SimulatedTransactionRequest> generate(
            int totalTransactions,
            List<Long> accountIds
    ) {
        return generate(
                totalTransactions,
                accountIds,
                ThreadLocalRandom.current()
        );
    }

    List<SimulatedTransactionRequest> generate(
            int totalTransactions,
            List<Long> accountIds,
            Random random
    ) {
        validateInput(totalTransactions, accountIds);

        Objects.requireNonNull(
                random,
                "Random generator cannot be null."
        );

        // Validate null elements before List.copyOf().
        if (accountIds.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException(
                    "Account IDs must be non-null and unique."
            );
        }

        if (accountIds.stream().distinct().count() != accountIds.size()) {
            throw new IllegalArgumentException(
                    "Account IDs must be non-null and unique."
            );
        }

        if (accountIds.size() < 2) {
            throw new IllegalArgumentException(
                    "At least two accounts are required."
            );
        }

        // Safe after null and duplicate validation.
        List<Long> validAccountIds = List.copyOf(accountIds);

        return IntStream.range(0, totalTransactions)
                .mapToObj(index ->
                        generateRequest(index, validAccountIds, random)
                )
                .toList();
    }

    private SimulatedTransactionRequest generateRequest(
            int index,
            List<Long> accountIds,
            Random random
    ) {
        TransactionType type = TransactionType.values()[
                index % TransactionType.values().length
                ];

        BigDecimal amount = generateAmount(random);

        Long sourceAccountId = null;
        Long destinationAccountId = null;

        switch (type) {

            case DEPOSIT ->
                    destinationAccountId = selectAccount(accountIds, random);

            case WITHDRAWAL ->
                    sourceAccountId = selectAccount(accountIds, random);

            case TRANSFER -> {
                sourceAccountId = selectAccount(accountIds, random);

                do {
                    destinationAccountId =
                            selectAccount(accountIds, random);
                } while (sourceAccountId.equals(destinationAccountId));
            }
        }

        return new SimulatedTransactionRequest(
                "SIM-" + UUID.randomUUID(),
                type,
                sourceAccountId,
                destinationAccountId,
                amount
        );
    }

    private Long selectAccount(
            List<Long> accountIds,
            Random random
    ) {
        return accountIds.get(
                random.nextInt(accountIds.size())
        );
    }

    private BigDecimal generateAmount(Random random) {

        long minCents = MIN_AMOUNT
                .movePointRight(2)
                .longValueExact();

        long maxCents = MAX_AMOUNT
                .movePointRight(2)
                .longValueExact();

        long cents = random.nextLong(minCents, maxCents + 1);

        return BigDecimal.valueOf(cents, 2)
                .setScale(2, RoundingMode.UNNECESSARY);
    }

    private void validateInput(
            int totalTransactions,
            List<Long> accountIds
    ) {
        if (totalTransactions <= 0) {
            throw new IllegalArgumentException(
                    "Total transactions must be greater than zero."
            );
        }

        if (accountIds == null || accountIds.isEmpty()) {
            throw new IllegalArgumentException(
                    "Account IDs cannot be null or empty."
            );
        }
    }
}